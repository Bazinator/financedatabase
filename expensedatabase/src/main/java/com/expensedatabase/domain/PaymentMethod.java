package com.expensedatabase.domain;

import java.util.Locale;

public enum PaymentMethod {
    CASH,
    BANK;

    public static PaymentMethod fromSheet(String value) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Payment method is required");
        }
        try {
            return valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException("Unsupported payment method: " + value);
        }
    }
}
