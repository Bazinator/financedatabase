package com.expensedatabase.domain;

import java.util.Arrays;
import java.util.Locale;

public enum Category {
    EDUCATION,
    ESSENTIAL,
    EMERGENCY,
    FOOD_AND_DRINK,
    ENTERTAINMENT,
    TRANSPORT,
    SHOPPING,
    VICES,
    INVESTMENT,
    SPEND;

    public static Category fromSheet(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String normalized = value.trim().toUpperCase(Locale.ROOT)
                .replace("&", "AND")
                .replaceAll("[^A-Z0-9]+", "_")
                .replaceAll("^_|_$", "");
        return Arrays.stream(values())
                .filter(category -> category.name().equals(normalized))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Unsupported category: " + value));
    }
}
