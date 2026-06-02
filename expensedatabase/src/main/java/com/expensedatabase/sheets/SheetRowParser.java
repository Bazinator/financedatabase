package com.expensedatabase.sheets;

import com.expensedatabase.domain.Category;
import com.expensedatabase.domain.Expense;
import com.expensedatabase.domain.PaymentMethod;
import com.expensedatabase.domain.SyncIssue;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Component;

@Component
public class SheetRowParser {
    private static final List<String> REQUIRED_HEADERS = List.of(
            "Date", "Category", "Merchant", "Amount", "Payment Method (Cash / Bank)", "Description");
    private static final List<DateTimeFormatter> DATE_FORMATS = List.of(
            DateTimeFormatter.ISO_LOCAL_DATE,
            DateTimeFormatter.ofPattern("M-d-yyyy", Locale.US),
            DateTimeFormatter.ofPattern("M/d/yyyy", Locale.US));

    public ParsedSheet parse(SheetSnapshot snapshot) {
        List<List<Object>> values = snapshot.values();
        if (values.isEmpty()) {
            throw new IllegalArgumentException("Sheet is empty");
        }
        validateHeaders(values.getFirst());

        List<Expense> candidates = new ArrayList<>();
        List<SyncIssue> issues = new ArrayList<>();
        Map<Integer, UUID> idsToWrite = new LinkedHashMap<>();
        Set<UUID> idsPresentInSheet = new LinkedHashSet<>();
        Map<UUID, List<Integer>> sourceRowsById = new LinkedHashMap<>();

        for (int index = 1; index < values.size(); index++) {
            int sourceRow = index + 1;
            List<Object> row = values.get(index);
            if (isBlank(row)) {
                continue;
            }
            UUID id = readOrGenerateId(row, sourceRow, idsToWrite, issues);
            if (id == null) {
                continue;
            }
            idsPresentInSheet.add(id);
            sourceRowsById.computeIfAbsent(id, ignored -> new ArrayList<>()).add(sourceRow);
            try {
                candidates.add(new Expense(
                        id,
                        sourceRow,
                        parseDate(cell(row, 0)),
                        Category.fromSheet(cell(row, 1)),
                        required(cell(row, 2), "Merchant"),
                        parseAmount(cell(row, 3)),
                        PaymentMethod.fromSheet(cell(row, 4)),
                        nullable(cell(row, 5))));
            } catch (IllegalArgumentException ex) {
                issues.add(new SyncIssue(sourceRow, id, ex.getMessage()));
            }
        }

        Set<UUID> duplicateIds = new LinkedHashSet<>();
        sourceRowsById.forEach((id, sourceRows) -> {
            if (sourceRows.size() > 1) {
                duplicateIds.add(id);
                sourceRows.forEach(sourceRow -> issues.add(new SyncIssue(sourceRow, id, "Duplicate Expense ID: " + id)));
            }
        });
        List<Expense> accepted = candidates.stream()
                .filter(expense -> !duplicateIds.contains(expense.id()))
                .toList();
        return new ParsedSheet(accepted, issues, idsToWrite, idsPresentInSheet);
    }

    private void validateHeaders(List<Object> headerRow) {
        for (int index = 0; index < REQUIRED_HEADERS.size(); index++) {
            String actual = cell(headerRow, index);
            if (!REQUIRED_HEADERS.get(index).equals(actual)) {
                throw new IllegalArgumentException(
                        "Expected header '" + REQUIRED_HEADERS.get(index) + "' in column " + (index + 1)
                                + " but found '" + actual + "'");
            }
        }
        String idHeader = cell(headerRow, 6);
        if (idHeader != null && !idHeader.isBlank() && !"Expense ID".equals(idHeader)) {
            throw new IllegalArgumentException("Expected header 'Expense ID' in column 7 but found '" + idHeader + "'");
        }
    }

    private UUID readOrGenerateId(
            List<Object> row,
            int sourceRow,
            Map<Integer, UUID> idsToWrite,
            List<SyncIssue> issues) {
        String rawId = cell(row, 6);
        if (rawId == null || rawId.isBlank()) {
            UUID id = UUID.randomUUID();
            idsToWrite.put(sourceRow, id);
            return id;
        }
        try {
            return UUID.fromString(rawId.trim());
        } catch (IllegalArgumentException ex) {
            issues.add(new SyncIssue(sourceRow, null, "Invalid Expense ID: " + rawId));
            return null;
        }
    }

    private LocalDate parseDate(String value) {
        String required = required(value, "Date");
        for (DateTimeFormatter formatter : DATE_FORMATS) {
            try {
                return LocalDate.parse(required, formatter);
            } catch (DateTimeParseException ignored) {
                // Try the next supported representation.
            }
        }
        throw new IllegalArgumentException("Unsupported date format: " + value);
    }

    private BigDecimal parseAmount(String value) {
        String normalized = required(value, "Amount").replace("$", "").replace(",", "").trim();
        if (normalized.startsWith("(") && normalized.endsWith(")")) {
            normalized = "-" + normalized.substring(1, normalized.length() - 1);
        }
        try {
            return new BigDecimal(normalized);
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException("Invalid amount: " + value);
        }
    }

    private boolean isBlank(List<Object> row) {
        for (int index = 0; index < Math.min(6, row.size()); index++) {
            if (cell(row, index) != null && !cell(row, index).isBlank()) {
                return false;
            }
        }
        return true;
    }

    private String required(String value, String name) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(name + " is required");
        }
        return value.trim();
    }

    private String nullable(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private String cell(List<Object> row, int index) {
        if (index >= row.size() || row.get(index) == null) {
            return null;
        }
        return row.get(index).toString().trim();
    }

    public record ParsedSheet(
            List<Expense> expenses,
            List<SyncIssue> issues,
            Map<Integer, UUID> idsToWrite,
            Set<UUID> idsPresentInSheet) {
    }
}
