package com.expensedatabase.domain;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public record Expense(
        UUID id,
        int sourceRow,
        LocalDate date,
        Category category,
        String merchant,
        BigDecimal amount,
        PaymentMethod paymentMethod,
        String description) {
}
