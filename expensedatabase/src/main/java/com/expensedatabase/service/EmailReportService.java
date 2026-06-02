package com.expensedatabase.service;

import com.expensedatabase.config.AppProperties;
import com.expensedatabase.domain.DeliveryResult;
import com.expensedatabase.domain.SyncResult;
import com.expensedatabase.domain.WeeklyReport;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

@Service
public class EmailReportService {
    private final ExpenseSyncService syncService;
    private final ReportService reportService;
    private final JdbcTemplate jdbcTemplate;
    private final JavaMailSender mailSender;
    private final AppProperties properties;
    private final String smtpHost;

    public EmailReportService(
            ExpenseSyncService syncService,
            ReportService reportService,
            JdbcTemplate jdbcTemplate,
            JavaMailSender mailSender,
            AppProperties properties,
            @Value("${spring.mail.host:}") String smtpHost) {
        this.syncService = syncService;
        this.reportService = reportService;
        this.jdbcTemplate = jdbcTemplate;
        this.mailSender = mailSender;
        this.properties = properties;
        this.smtpHost = smtpHost;
    }

    public DeliveryResult sendWeekly(LocalDate asOf) {
        SyncResult syncResult = null;
        String syncWarning = null;
        try {
            syncResult = syncService.sync();
        } catch (Exception ex) {
            syncWarning = "Pre-email sync failed; this report uses the last stored data.";
        }

        WeeklyReport report = withWarning(reportService.weekly(asOf), syncWarning);
        validateEmailConfiguration();
        Long deliveryId = reserveDelivery(report.weekStart(), properties.getReportRecipient(), syncResult);
        if (deliveryId == null) {
            return new DeliveryResult("SKIPPED", null, report, "Weekly report has already been sent");
        }

        try {
            SimpleMailMessage message = new SimpleMailMessage();
            message.setTo(properties.getReportRecipient());
            message.setFrom(properties.getReportFrom());
            message.setSubject("Weekly spending report: " + report.weekStart() + " to " + report.weekEnd());
            message.setText(body(report));
            mailSender.send(message);
            jdbcTemplate.update("""
                    update report_deliveries set status = 'SENT', sent_at = now(), failure_reason = null where id = ?
                    """, deliveryId);
            return new DeliveryResult("SENT", deliveryId, report, null);
        } catch (Exception ex) {
            jdbcTemplate.update("""
                    update report_deliveries set status = 'FAILED', failure_reason = ? where id = ?
                    """, ex.getMessage(), deliveryId);
            throw new IllegalStateException("Unable to send weekly email: " + ex.getMessage(), ex);
        }
    }

    private Long reserveDelivery(LocalDate periodStart, String recipient, SyncResult syncResult) {
        List<Long> ids = jdbcTemplate.query("""
                insert into report_deliveries(period_start, recipient, sync_run_id, status)
                values (?, ?, ?, 'PENDING')
                on conflict(period_start, recipient) do update
                    set sync_run_id = excluded.sync_run_id, status = 'PENDING',
                        attempted_at = now(), failure_reason = null
                    where report_deliveries.status = 'FAILED'
                       or (report_deliveries.status = 'PENDING'
                           and report_deliveries.attempted_at < now() - interval '30 minutes')
                returning id
                """, (resultSet, rowNumber) -> resultSet.getLong(1),
                periodStart,
                recipient,
                syncResult == null ? null : syncResult.syncRunId());
        return ids.isEmpty() ? null : ids.getFirst();
    }

    private WeeklyReport withWarning(WeeklyReport report, String warning) {
        if (warning == null) {
            return report;
        }
        List<String> warnings = new ArrayList<>(report.warnings());
        warnings.add(warning);
        return new WeeklyReport(
                report.asOf(),
                report.weekStart(),
                report.weekEnd(),
                report.weeklySpend(),
                report.monthToDateSpend(),
                report.monthlyBudget(),
                report.remainingBudget(),
                report.percentUsed(),
                report.projectedMonthEndSpend(),
                report.monthToDateInvestments(),
                report.categories(),
                report.lastSuccessfulSync(),
                warnings);
    }

    private void validateEmailConfiguration() {
        if (smtpHost == null || smtpHost.isBlank()) {
            throw new IllegalStateException("SMTP_HOST is required for email delivery");
        }
        if (properties.getReportRecipient() == null || properties.getReportRecipient().isBlank()) {
            throw new IllegalStateException("REPORT_RECIPIENT is required for email delivery");
        }
        if (properties.getReportFrom() == null || properties.getReportFrom().isBlank()) {
            throw new IllegalStateException("REPORT_FROM or SMTP_USERNAME is required for email delivery");
        }
    }

    private String body(WeeklyReport report) {
        StringBuilder body = new StringBuilder();
        body.append("Weekly spending report through ").append(report.asOf()).append("\n\n")
                .append("Week spend: ").append(report.weeklySpend()).append("\n")
                .append("Month-to-date spend: ").append(report.monthToDateSpend()).append("\n")
                .append("Monthly budget: ").append(report.monthlyBudget()).append("\n")
                .append("Remaining budget: ").append(report.remainingBudget()).append("\n")
                .append("Budget used: ").append(report.percentUsed()).append("%\n")
                .append("Projected month-end spend: ").append(report.projectedMonthEndSpend()).append("\n")
                .append("Month-to-date investments: ").append(report.monthToDateInvestments()).append("\n");
        if (!report.warnings().isEmpty()) {
            body.append("\nWarnings:\n");
            report.warnings().forEach(warning -> body.append("- ").append(warning).append("\n"));
        }
        body.append("\nCategories:\n");
        report.categories().forEach((category, summary) -> body.append("- ")
                .append(category).append(": week ").append(summary.weekSpend())
                .append(", month ").append(summary.monthToDateSpend())
                .append(summary.monthlyBudget() == null ? "" : ", budget " + summary.monthlyBudget())
                .append("\n"));
        return body.toString();
    }
}
