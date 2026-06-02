package com.expensedatabase.service;

import com.expensedatabase.domain.Category;
import com.expensedatabase.domain.WeeklyReport;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Date;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

@Service
public class ReportService {
    private static final BigDecimal ONE_HUNDRED = new BigDecimal("100");
    private final JdbcTemplate jdbcTemplate;
    private final BudgetService budgetService;
    private final ExpenseSyncService syncService;

    public ReportService(JdbcTemplate jdbcTemplate, BudgetService budgetService, ExpenseSyncService syncService) {
        this.jdbcTemplate = jdbcTemplate;
        this.budgetService = budgetService;
        this.syncService = syncService;
    }

    public WeeklyReport weekly(LocalDate asOf) {
        LocalDate weekStart = asOf.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        LocalDate weekEnd = weekStart.plusDays(6);
        LocalDate monthStart = asOf.withDayOfMonth(1);
        Map<String, BigDecimal> goals = budgetService.resolvedGoals(YearMonth.from(asOf));
        Map<Category, Spend> spends = loadSpends(monthStart, asOf, weekStart);
        Spend totalSpend = loadTotalSpend(monthStart, asOf, weekStart);
        BigDecimal monthlySpend = totalSpend.monthToDate();
        BigDecimal weeklySpend = totalSpend.weekToDate();
        BigDecimal monthlyBudget = goals.get(BudgetService.TOTAL);
        BigDecimal investments = amount(spends.get(Category.INVESTMENT), Spend::monthToDate);
        Map<Category, WeeklyReport.CategorySummary> categories = new EnumMap<>(Category.class);

        for (Category category : Category.values()) {
            if (category == Category.INVESTMENT) {
                continue;
            }
            Spend spend = spends.getOrDefault(category, Spend.ZERO);
            BigDecimal goal = goals.get(category.name());
            categories.put(category, new WeeklyReport.CategorySummary(
                    spend.weekToDate(),
                    spend.monthToDate(),
                    goal,
                    goal == null ? null : goal.subtract(spend.monthToDate())));
        }

        List<String> warnings = new ArrayList<>();
        Integer rejected = jdbcTemplate.query("""
                select rejected_count
                  from sync_runs
                 where status in ('SUCCESS', 'DEGRADED')
                 order by finished_at desc
                 limit 1
                """, resultSet -> resultSet.next() ? resultSet.getInt(1) : 0);
        if (rejected != null && rejected > 0) {
            warnings.add("The latest sync rejected " + rejected + " row(s).");
        }

        return new WeeklyReport(
                asOf,
                weekStart,
                weekEnd,
                weeklySpend,
                monthlySpend,
                monthlyBudget,
                monthlyBudget.subtract(monthlySpend),
                ratio(monthlySpend, monthlyBudget),
                monthlySpend.multiply(BigDecimal.valueOf(asOf.lengthOfMonth()))
                        .divide(BigDecimal.valueOf(asOf.getDayOfMonth()), 2, RoundingMode.HALF_UP),
                investments,
                categories,
                syncService.lastSuccessfulSync(),
                warnings);
    }

    private Map<Category, Spend> loadSpends(LocalDate monthStart, LocalDate asOf, LocalDate weekStart) {
        Map<Category, Spend> spends = new EnumMap<>(Category.class);
        jdbcTemplate.queryForList("""
                select category,
                       coalesce(sum(case when expense_date >= ? then amount else 0 end), 0) week_spend,
                       coalesce(sum(amount), 0) month_spend
                  from expenses
                 where active = true
                   and expense_date between ? and ?
                 group by category
                """, Date.valueOf(weekStart), Date.valueOf(monthStart), Date.valueOf(asOf))
                .forEach(row -> {
                    String rawCategory = (String) row.get("category");
                    if (rawCategory != null) {
                        spends.put(Category.valueOf(rawCategory), new Spend(
                                (BigDecimal) row.get("week_spend"),
                                (BigDecimal) row.get("month_spend")));
                    }
                });
        return spends;
    }

    private Spend loadTotalSpend(LocalDate monthStart, LocalDate asOf, LocalDate weekStart) {
        return jdbcTemplate.query("""
                select coalesce(sum(case when expense_date >= ? then amount else 0 end), 0) week_spend,
                       coalesce(sum(amount), 0) month_spend
                  from expenses
                 where active = true
                   and expense_date between ? and ?
                   and (category is null or category <> 'INVESTMENT')
                """, resultSet -> {
                    resultSet.next();
                    return new Spend(resultSet.getBigDecimal("week_spend"), resultSet.getBigDecimal("month_spend"));
                }, Date.valueOf(weekStart), Date.valueOf(monthStart), Date.valueOf(asOf));
    }

    private BigDecimal amount(Spend spend, AmountSelector selector) {
        return spend == null ? BigDecimal.ZERO : selector.select(spend);
    }

    private BigDecimal ratio(BigDecimal value, BigDecimal total) {
        return value.multiply(ONE_HUNDRED).divide(total, 2, RoundingMode.HALF_UP);
    }

    private record Spend(BigDecimal weekToDate, BigDecimal monthToDate) {
        private static final Spend ZERO = new Spend(BigDecimal.ZERO, BigDecimal.ZERO);
    }

    @FunctionalInterface
    private interface AmountSelector {
        BigDecimal select(Spend spend);
    }
}
