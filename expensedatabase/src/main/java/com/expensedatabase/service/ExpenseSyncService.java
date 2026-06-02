package com.expensedatabase.service;

import com.expensedatabase.domain.Expense;
import com.expensedatabase.domain.SyncIssue;
import com.expensedatabase.domain.SyncResult;
import com.expensedatabase.sheets.SheetRowParser;
import com.expensedatabase.sheets.SheetsClient;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.sql.Date;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Collections;
import java.util.Set;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class ExpenseSyncService {
    private static final long SYNC_LOCK_ID = 721_004_311L;
    private final SheetsClient sheetsClient;
    private final SheetRowParser parser;
    private final JdbcTemplate jdbcTemplate;
    private final TransactionTemplate transactionTemplate;

    public ExpenseSyncService(
            SheetsClient sheetsClient,
            SheetRowParser parser,
            JdbcTemplate jdbcTemplate,
            PlatformTransactionManager transactionManager) {
        this.sheetsClient = sheetsClient;
        this.parser = parser;
        this.jdbcTemplate = jdbcTemplate;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
    }

    public SyncResult sync() {
        try {
            return transactionTemplate.execute(status -> syncInTransaction());
        } catch (Exception ex) {
            jdbcTemplate.update("""
                    insert into sync_runs(status, finished_at, error_message)
                    values ('FAILED', now(), ?)
                    """, rootMessage(ex));
            throw new IllegalStateException("Expense synchronization failed: " + rootMessage(ex), ex);
        }
    }

    public Instant lastSuccessfulSync() {
        return jdbcTemplate.query("""
                select max(finished_at) from sync_runs where status in ('SUCCESS', 'DEGRADED')
                """, resultSet -> resultSet.next() && resultSet.getTimestamp(1) != null
                ? resultSet.getTimestamp(1).toInstant()
                : null);
    }

    private SyncResult syncInTransaction() {
        Boolean acquired = jdbcTemplate.queryForObject(
                "select pg_try_advisory_xact_lock(?)", Boolean.class, SYNC_LOCK_ID);
        if (!Boolean.TRUE.equals(acquired)) {
            return SyncResult.skipped("Another synchronization is already running");
        }

        Long runId = jdbcTemplate.queryForObject("""
                insert into sync_runs(status) values ('RUNNING') returning id
                """, Long.class);
        try {
            SheetRowParser.ParsedSheet parsed = parser.parse(sheetsClient.fetchExpenses());
            sheetsClient.writeExpenseIds(parsed.idsToWrite());

            int inserted = 0;
            int updated = 0;
            for (Expense expense : parsed.expenses()) {
                boolean exists = Boolean.TRUE.equals(jdbcTemplate.queryForObject(
                        "select exists(select 1 from expenses where expense_id = ?)",
                        Boolean.class,
                        expense.id()));
                upsert(expense);
                if (exists) {
                    updated++;
                } else {
                    inserted++;
                }
            }
            int deactivated = deactivateMissing(parsed.idsPresentInSheet());
            parsed.issues().forEach(issue -> saveIssue(runId, issue));
            String runStatus = parsed.issues().isEmpty() ? "SUCCESS" : "DEGRADED";
            jdbcTemplate.update("""
                    update sync_runs
                       set finished_at = now(), status = ?, inserted_count = ?, updated_count = ?,
                           deactivated_count = ?, rejected_count = ?
                     where id = ?
                    """, runStatus, inserted, updated, deactivated, parsed.issues().size(), runId);
            return new SyncResult(
                    runId, runStatus, inserted, updated, deactivated, parsed.issues().size(), parsed.issues(), null);
        } catch (Exception ex) {
            throw new IllegalStateException(ex);
        }
    }

    private void upsert(Expense expense) {
        jdbcTemplate.update("""
                insert into expenses(
                    expense_id, source_row, expense_date, category, merchant, amount,
                    payment_method, description, source_hash, active)
                values (?, ?, ?, ?, ?, ?, ?, ?, ?, true)
                on conflict(expense_id) do update set
                    source_row = excluded.source_row,
                    expense_date = excluded.expense_date,
                    category = excluded.category,
                    merchant = excluded.merchant,
                    amount = excluded.amount,
                    payment_method = excluded.payment_method,
                    description = excluded.description,
                    source_hash = excluded.source_hash,
                    active = true,
                    last_synced_at = now()
                """,
                expense.id(),
                expense.sourceRow(),
                Date.valueOf(expense.date()),
                expense.category() == null ? null : expense.category().name(),
                expense.merchant(),
                expense.amount(),
                expense.paymentMethod().name(),
                expense.description(),
                hash(expense));
    }

    private int deactivateMissing(Set<UUID> idsPresent) {
        if (idsPresent.isEmpty()) {
            return jdbcTemplate.update("update expenses set active = false, last_synced_at = now() where active = true");
        }
        String placeholders = String.join(",", Collections.nCopies(idsPresent.size(), "?"));
        return jdbcTemplate.update(
                "update expenses set active = false, last_synced_at = now() where active = true and expense_id not in ("
                        + placeholders + ")",
                idsPresent.toArray());
    }

    private void saveIssue(Long runId, SyncIssue issue) {
        jdbcTemplate.update("""
                insert into sync_issues(sync_run_id, source_row, expense_id, reason)
                values (?, ?, ?, ?)
                """, runId, issue.sourceRow(), issue.expenseId(), issue.reason());
    }

    private String hash(Expense expense) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(expense.toString().getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 is unavailable", ex);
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
