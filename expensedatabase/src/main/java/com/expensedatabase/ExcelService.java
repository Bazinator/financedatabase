package com.expensedatabase;

import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.DateUtil;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;

public class ExcelService {
    static final Path DEFAULT_FILE_PATH = Paths.get("data", "Mikey's Money.xlsx");
    private static final String SHEET_NAME = "Sheet6";

    private static final int COL_DATE = 0;
    private static final int COL_CATEGORY = 1;
    private static final int COL_MERCHANT = 2;
    private static final int COL_AMOUNT = 3;
    private static final int COL_PAYMENT_METHOD = 4;
    private static final int COL_DESCRIPTION = 5;

    private static final DateTimeFormatter[] DATE_PATTERNS = new DateTimeFormatter[] {
            DateTimeFormatter.ofPattern("M-d-yyyy", Locale.US),
            DateTimeFormatter.ofPattern("M/d/yyyy", Locale.US),
            DateTimeFormatter.ofPattern("MM-dd-yyyy", Locale.US),
            DateTimeFormatter.ofPattern("MM/dd/yyyy", Locale.US)
    };
    private final DataFormatter dataFormatter = new DataFormatter();

    public List<Expenses> loadExpenses() throws IOException {
        return loadExpenses(DEFAULT_FILE_PATH);
    }

    public List<Expenses> loadExpenses(Path excelPath) throws IOException {
        List<Expenses> expenses = new ArrayList<>();

        try (InputStream inputStream = Files.newInputStream(excelPath);
                Workbook workbook = WorkbookFactory.create(inputStream)) {

            Sheet sheet = workbook.getSheet(SHEET_NAME);
            if (sheet == null) {
                throw new IllegalArgumentException("Sheet not found: " + SHEET_NAME);
            }

            for (int rowIndex = 1; rowIndex <= sheet.getLastRowNum(); rowIndex++) {
                Row row = sheet.getRow(rowIndex);
                if (row == null || isRowEmpty(row, COL_DATE, COL_DESCRIPTION)) {
                    continue;
                }

                int rowNumber = rowIndex + 1;
                try {
                    LocalDate date = parseDate(row.getCell(COL_DATE), rowNumber);
                    Expenses.Category category = Expenses.Category.fromCellValue(getCellAsString(row.getCell(COL_CATEGORY)));
                    String merchant = getCellAsString(row.getCell(COL_MERCHANT));
                    if (merchant == null || merchant.isBlank()) {
                        continue;
                    }
                    BigDecimal amount = parseAmount(row.getCell(COL_AMOUNT), rowNumber);
                    if (amount == null) {
                        continue;
                    }
                    Expenses.PaymentMethod paymentMethod = parsePaymentMethod(row.getCell(COL_PAYMENT_METHOD));
                    if (paymentMethod == null) {
                        continue;
                    }
                    String description = getCellAsString(row.getCell(COL_DESCRIPTION));

                    expenses.add(new Expenses(date, category, merchant, amount, paymentMethod, description));
                } catch (IllegalArgumentException ex) {
                    throw new IllegalArgumentException("Invalid expense row " + rowNumber + " in sheet '" + SHEET_NAME + "': " + ex.getMessage(), ex);
                }
            }
        }

        return expenses;
    }

    private String getCellAsString(Cell cell) {
        if (cell == null) {
            return null;
        }

        String value = dataFormatter.formatCellValue(cell);
        return value == null ? null : value.trim();
    }

    private Expenses.PaymentMethod parsePaymentMethod(Cell cell) {
        String value = getCellAsString(cell);
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return Expenses.PaymentMethod.fromCellValue(value);
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException("Invalid payment method '" + value + "'");
        }
    }

    private LocalDate parseDate(Cell cell, int rowNumber) {
        if (cell == null || cell.getCellType() == CellType.BLANK) {
            throw new IllegalArgumentException("Missing date");
        }

        if (cell.getCellType() == CellType.NUMERIC && DateUtil.isCellDateFormatted(cell)) {
            return cell.getLocalDateTimeCellValue().toLocalDate();
        }

        String value = getCellAsString(cell);
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Missing date");
        }

        for (DateTimeFormatter pattern : DATE_PATTERNS) {
            try {
                return LocalDate.parse(value, pattern);
            } catch (DateTimeParseException ignored) {
                // Try the next pattern.
            }
        }

        throw new IllegalArgumentException("Unsupported date format '" + value + "'");
    }

    private BigDecimal parseAmount(Cell cell, int rowNumber) {
        if (cell == null || cell.getCellType() == CellType.BLANK) {
            return null;
            //throw new IllegalArgumentException("Missing amount");
        }

        if (cell.getCellType() == CellType.NUMERIC) {
            return BigDecimal.valueOf(cell.getNumericCellValue());
        }

        String value = getCellAsString(cell);
        if (value == null || value.isBlank()) {
            return null;
            //throw new IllegalArgumentException("Missing amount");
        }

        String normalized = value.replace("$", "").replace(",", "").trim();
        if (normalized.startsWith("(") && normalized.endsWith(")")) {
            normalized = "-" + normalized.substring(1, normalized.length() - 1);
        }

        try {
            return new BigDecimal(normalized);
        } catch (NumberFormatException ex) {
            return null;
            //throw new IllegalArgumentException("Invalid amount '" + value + "'", ex);
        }
    }

    private boolean isRowEmpty(Row row, int fromCol, int toCol) {
        for (int col = fromCol; col <= toCol; col++) {
            String value = getCellAsString(row.getCell(col));
            if (value != null && !value.isBlank()) {
                return false;
            }
        }
        return true;
    }
}
