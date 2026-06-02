package com.expensedatabase.web;

import com.expensedatabase.config.AppProperties;
import com.expensedatabase.domain.DeliveryResult;
import com.expensedatabase.domain.SyncResult;
import com.expensedatabase.domain.WeeklyReport;
import com.expensedatabase.service.BudgetService;
import com.expensedatabase.service.EmailReportService;
import com.expensedatabase.service.ExpenseSyncService;
import com.expensedatabase.service.ReportService;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Map;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class ExpenseApiController {
    private final ExpenseSyncService syncService;
    private final ReportService reportService;
    private final EmailReportService emailReportService;
    private final BudgetService budgetService;
    private final AppProperties properties;

    public ExpenseApiController(
            ExpenseSyncService syncService,
            ReportService reportService,
            EmailReportService emailReportService,
            BudgetService budgetService,
            AppProperties properties) {
        this.syncService = syncService;
        this.reportService = reportService;
        this.emailReportService = emailReportService;
        this.budgetService = budgetService;
        this.properties = properties;
    }

    @PostMapping("/sync")
    public SyncResult sync() {
        return syncService.sync();
    }

    @GetMapping("/reports/weekly")
    public WeeklyReport weeklyReport(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate asOf) {
        return reportService.weekly(defaultAsOf(asOf));
    }

    @PostMapping("/reports/weekly/email")
    public DeliveryResult emailWeeklyReport(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate asOf) {
        return emailReportService.sendWeekly(defaultAsOf(asOf));
    }

    @GetMapping("/budgets/{month}")
    public Map<String, BigDecimal> budget(@PathVariable YearMonth month) {
        return budgetService.resolvedGoals(month);
    }

    @PutMapping("/budgets/defaults")
    public Map<String, BigDecimal> replaceDefaults(@RequestBody Map<String, BigDecimal> goals) {
        return budgetService.replaceDefaults(goals);
    }

    @PutMapping("/budgets/{month}")
    public Map<String, BigDecimal> replaceOverrides(
            @PathVariable YearMonth month,
            @RequestBody Map<String, BigDecimal> goals) {
        return budgetService.replaceOverrides(month, goals);
    }

    private LocalDate defaultAsOf(LocalDate asOf) {
        return asOf == null ? LocalDate.now(properties.zoneId()) : asOf;
    }
}
