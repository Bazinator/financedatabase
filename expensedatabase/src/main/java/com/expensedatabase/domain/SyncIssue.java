package com.expensedatabase.domain;

import java.util.UUID;

public record SyncIssue(int sourceRow, UUID expenseId, String reason) {
}
