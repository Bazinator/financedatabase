package com.expensedatabase.service;

import com.expensedatabase.domain.Category;
import java.math.BigDecimal;
import java.sql.Date;
import java.time.YearMonth;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class BudgetService {
    public static final String TOTAL = "TOTAL";
    private final JdbcTemplate jdbcTemplate;

    public BudgetService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Transactional
    public Map<String, BigDecimal> replaceDefaults(Map<String, BigDecimal> goals) {
        Map<String, BigDecimal> normalizedGoals = normalizeGoals(goals);
        validateGoals(normalizedGoals, true);
        jdbcTemplate.update("delete from budget_goals where override_month is null");
        normalizedGoals.forEach((key, amount) -> jdbcTemplate.update("""
                insert into budget_goals(override_month, goal_key, amount) values (null, ?, ?)
                """, key, amount));
        return resolvedGoals(YearMonth.now());
    }

    @Transactional
    public Map<String, BigDecimal> replaceOverrides(YearMonth month, Map<String, BigDecimal> goals) {
        Map<String, BigDecimal> normalizedGoals = normalizeGoals(goals);
        validateGoals(normalizedGoals, false);
        Date firstDay = Date.valueOf(month.atDay(1));
        jdbcTemplate.update("delete from budget_goals where override_month = ?", firstDay);
        normalizedGoals.forEach((key, amount) -> jdbcTemplate.update("""
                insert into budget_goals(override_month, goal_key, amount) values (?, ?, ?)
                """, firstDay, key, amount));
        return resolvedGoals(month);
    }

    public Map<String, BigDecimal> resolvedGoals(YearMonth month) {
        Map<String, BigDecimal> goals = new LinkedHashMap<>();
        jdbcTemplate.queryForList("""
                select goal_key, amount
                  from budget_goals
                 where override_month is null
                    or override_month = ?
                 order by override_month nulls first
                """, Date.valueOf(month.atDay(1)))
                .forEach(row -> goals.put((String) row.get("goal_key"), (BigDecimal) row.get("amount")));
        if (!goals.containsKey(TOTAL)) {
            throw new IllegalStateException("A recurring TOTAL monthly budget is required");
        }
        return goals;
    }

    private void validateGoals(Map<String, BigDecimal> goals, boolean requireTotal) {
        if (goals == null || goals.isEmpty()) {
            if (requireTotal) {
                throw new IllegalArgumentException("At least a TOTAL monthly budget is required");
            }
            return;
        }
        goals.forEach((key, amount) -> {
            String normalized = normalizeKey(key);
            if (!TOTAL.equals(normalized)) {
                Category.valueOf(normalized);
            }
            if (amount == null || amount.signum() < 0) {
                throw new IllegalArgumentException("Budget amounts must be non-negative");
            }
        });
        if (requireTotal && (!goals.containsKey(TOTAL) || goals.get(TOTAL).signum() <= 0)) {
            throw new IllegalArgumentException("TOTAL monthly budget must be positive");
        }
    }

    private Map<String, BigDecimal> normalizeGoals(Map<String, BigDecimal> goals) {
        Map<String, BigDecimal> normalized = new LinkedHashMap<>();
        if (goals != null) {
            goals.forEach((key, amount) -> normalized.put(normalizeKey(key), amount));
        }
        return normalized;
    }

    private String normalizeKey(String key) {
        if (key == null || key.isBlank()) {
            throw new IllegalArgumentException("Budget key is required");
        }
        return key.trim().toUpperCase();
    }
}
