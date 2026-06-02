package com.expensedatabase.sheets;

import static org.assertj.core.api.Assertions.assertThat;

import com.expensedatabase.domain.Category;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class SheetRowParserTest {
    private final SheetRowParser parser = new SheetRowParser();

    @Test
    void parsesExpenseAndGeneratesMissingId() {
        SheetRowParser.ParsedSheet parsed = parser.parse(snapshot(List.of(
                "6/1/2026", "Food & Drink", "Cafe", "$12.50", "Bank", "Lunch")));

        assertThat(parsed.expenses()).hasSize(1);
        assertThat(parsed.expenses().getFirst().category()).isEqualTo(Category.FOOD_AND_DRINK);
        assertThat(parsed.expenses().getFirst().amount()).isEqualByComparingTo(new BigDecimal("12.50"));
        assertThat(parsed.idsToWrite()).containsKey(2);
        assertThat(parsed.issues()).isEmpty();
    }

    @Test
    void keepsValidRowsAndReportsInvalidRows() {
        SheetRowParser.ParsedSheet parsed = parser.parse(new SheetSnapshot(List.of(
                headers(),
                List.of("6/1/2026", "Essential", "Rent", "1000", "Bank", "", UUID.randomUUID().toString()),
                List.of("bad-date", "Shopping", "Store", "50", "Bank", "", UUID.randomUUID().toString()))));

        assertThat(parsed.expenses()).hasSize(1);
        assertThat(parsed.issues()).hasSize(1);
        assertThat(parsed.issues().getFirst().reason()).contains("Unsupported date format");
    }

    @Test
    void rejectsEveryOccurrenceOfDuplicateId() {
        UUID id = UUID.randomUUID();
        SheetRowParser.ParsedSheet parsed = parser.parse(new SheetSnapshot(List.of(
                headers(),
                List.of("6/1/2026", "Essential", "Rent", "1000", "Bank", "", id.toString()),
                List.of("6/2/2026", "Shopping", "Store", "50", "Bank", "", id.toString()))));

        assertThat(parsed.expenses()).isEmpty();
        assertThat(parsed.issues()).hasSize(2);
    }

    @Test
    void rejectsDuplicateIdEvenWhenOneRowHasAnotherValidationProblem() {
        UUID id = UUID.randomUUID();
        SheetRowParser.ParsedSheet parsed = parser.parse(new SheetSnapshot(List.of(
                headers(),
                List.of("bad-date", "Essential", "Rent", "1000", "Bank", "", id.toString()),
                List.of("6/2/2026", "Shopping", "Store", "50", "Bank", "", id.toString()))));

        assertThat(parsed.expenses()).isEmpty();
        assertThat(parsed.issues()).hasSize(3);
    }

    @Test
    void parsesParenthesizedRefund() {
        SheetRowParser.ParsedSheet parsed = parser.parse(snapshot(List.of(
                "6/1/2026", "Shopping", "Return", "($25.00)", "Bank", "")));

        assertThat(parsed.expenses().getFirst().amount()).isEqualByComparingTo("-25.00");
    }

    private SheetSnapshot snapshot(List<Object> row) {
        return new SheetSnapshot(List.of(headers(), row));
    }

    private List<Object> headers() {
        return new ArrayList<>(List.of(
                "Date",
                "Category",
                "Merchant",
                "Amount",
                "Payment Method (Cash / Bank)",
                "Description",
                "Expense ID"));
    }
}
