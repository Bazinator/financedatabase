package com.expensedatabase.cli;

import com.expensedatabase.config.AppProperties;
import com.expensedatabase.domain.DeliveryResult;
import com.expensedatabase.domain.SyncResult;
import com.expensedatabase.service.BudgetService;
import com.expensedatabase.service.EmailReportService;
import com.expensedatabase.service.ExpenseSyncService;
import com.expensedatabase.service.ReportService;
import com.expensedatabase.service.TaskDueService;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.File;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Map;
import java.util.concurrent.Callable;
import org.springframework.stereotype.Component;
import picocli.CommandLine;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;
import picocli.CommandLine.Parameters;

@Component
@Command(name = "expense-reporting", mixinStandardHelpOptions = true)
public class ExpenseCli implements Runnable {
    private final ExpenseSyncService syncService;
    private final ReportService reportService;
    private final EmailReportService emailReportService;
    private final BudgetService budgetService;
    private final TaskDueService taskDueService;
    private final AppProperties properties;
    private final ObjectMapper objectMapper;

    public ExpenseCli(
            ExpenseSyncService syncService,
            ReportService reportService,
            EmailReportService emailReportService,
            BudgetService budgetService,
            TaskDueService taskDueService,
            AppProperties properties,
            ObjectMapper objectMapper) {
        this.syncService = syncService;
        this.reportService = reportService;
        this.emailReportService = emailReportService;
        this.budgetService = budgetService;
        this.taskDueService = taskDueService;
        this.properties = properties;
        this.objectMapper = objectMapper;
    }

    public int execute(String[] args) {
        CommandLine budget = new CommandLine(new BudgetCommand())
                .addSubcommand("put-defaults", new PutDefaultsCommand())
                .addSubcommand("put-overrides", new PutOverridesCommand())
                .addSubcommand("show", new ShowBudgetCommand());
        return new CommandLine(this)
                .addSubcommand("sync", new SyncCommand())
                .addSubcommand("report", new ReportCommand())
                .addSubcommand("send-weekly-report", new SendWeeklyReportCommand())
                .addSubcommand("budget", budget)
                .setExecutionExceptionHandler((ex, commandLine, parseResult) -> {
                    write(Map.of("status", "FAILED", "error", rootMessage(ex)));
                    return 1;
                })
                .execute(args);
    }

    @Override
    public void run() {
        CommandLine.usage(this, System.out);
    }

    @Command(name = "sync")
    class SyncCommand implements Callable<Integer> {
        @Option(names = "--if-due")
        private String ifDue;

        @Override
        public Integer call() {
            if (ifDue != null && !"nightly".equals(ifDue)) {
                throw new IllegalArgumentException("--if-due supports only: nightly");
            }
            SyncResult result = ifDue != null && !taskDueService.nightlySyncDue()
                    ? SyncResult.skipped("Nightly sync is not due")
                    : syncService.sync();
            write(result);
            return "DEGRADED".equals(result.status()) ? 2 : 0;
        }
    }

    @Command(name = "report")
    class ReportCommand implements Callable<Integer> {
        @Option(names = "--as-of")
        private LocalDate asOf;

        @Override
        public Integer call() {
            write(reportService.weekly(defaultAsOf(asOf)));
            return 0;
        }
    }

    @Command(name = "send-weekly-report")
    class SendWeeklyReportCommand implements Callable<Integer> {
        @Option(names = "--as-of")
        private LocalDate asOf;

        @Option(names = "--if-due")
        private boolean ifDue;

        @Override
        public Integer call() {
            if (ifDue && !taskDueService.weeklyReportDue()) {
                write(Map.of("status", "SKIPPED", "message", "Weekly report is not due"));
                return 0;
            }
            DeliveryResult result = emailReportService.sendWeekly(defaultAsOf(asOf));
            write(result);
            return 0;
        }
    }

    @Command(name = "budget")
    static class BudgetCommand implements Runnable {
        @Override
        public void run() {
            CommandLine.usage(this, System.out);
        }
    }

    @Command(name = "put-defaults")
    class PutDefaultsCommand implements Callable<Integer> {
        @Option(names = "--file", required = true)
        private File file;

        @Override
        public Integer call() throws Exception {
            write(budgetService.replaceDefaults(readGoals(file)));
            return 0;
        }
    }

    @Command(name = "put-overrides")
    class PutOverridesCommand implements Callable<Integer> {
        @Option(names = "--month", required = true)
        private YearMonth month;

        @Option(names = "--file", required = true)
        private File file;

        @Override
        public Integer call() throws Exception {
            write(budgetService.replaceOverrides(month, readGoals(file)));
            return 0;
        }
    }

    @Command(name = "show")
    class ShowBudgetCommand implements Callable<Integer> {
        @Option(names = "--month", required = true)
        private YearMonth month;

        @Override
        public Integer call() {
            write(budgetService.resolvedGoals(month));
            return 0;
        }
    }

    private Map<String, BigDecimal> readGoals(File file) throws Exception {
        return objectMapper.readValue(file, new TypeReference<>() {
        });
    }

    private LocalDate defaultAsOf(LocalDate asOf) {
        return asOf == null ? LocalDate.now(properties.zoneId()) : asOf;
    }

    private void write(Object value) {
        try {
            System.out.println(objectMapper.writeValueAsString(value));
        } catch (Exception ex) {
            throw new IllegalStateException("Unable to print JSON output", ex);
        }
    }

    private String rootMessage(Exception ex) {
        Throwable current = ex;
        while (current.getCause() != null) {
            current = current.getCause();
        }
        return current.getMessage() == null ? current.getClass().getSimpleName() : current.getMessage();
    }
}
