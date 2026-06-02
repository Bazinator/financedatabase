package com.expensedatabase.domain;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

public record WeeklyReport(
        LocalDate asOf,
        LocalDate weekStart,
        LocalDate weekEnd,
        BigDecimal weeklySpend,
        BigDecimal monthToDateSpend,
        BigDecimal monthlyBudget,
        BigDecimal remainingBudget,
        BigDecimal percentUsed,
        BigDecimal projectedMonthEndSpend,
        BigDecimal monthToDateInvestments,
        Map<Category, CategorySummary> categories,
        Instant lastSuccessfulSync,
        List<String> warnings) {

    public record CategorySummary(
            BigDecimal weekSpend,
            BigDecimal monthToDateSpend,
            BigDecimal monthlyBudget,
            BigDecimal remainingBudget) {
    }
}
