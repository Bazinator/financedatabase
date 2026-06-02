package com.expensedatabase.domain;

import java.util.List;

public record SyncResult(
        Long syncRunId,
        String status,
        int inserted,
        int updated,
        int deactivated,
        int rejected,
        List<SyncIssue> issues,
        String message) {

    public static SyncResult skipped(String message) {
        return new SyncResult(null, "SKIPPED", 0, 0, 0, 0, List.of(), message);
    }
}
