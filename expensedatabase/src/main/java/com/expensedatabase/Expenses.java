package com.expensedatabase;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collections;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

public class Expenses {
    private final LocalDate date;
    private final Category category;
    private final String merchant;
    private final BigDecimal amount;
    private final PaymentMethod paymentMethod;
    private final String description;

    public Expenses(
            LocalDate date,
            Category category,
            String merchant,
            BigDecimal amount,
            PaymentMethod paymentMethod,
            String description) {
        if (date == null) {
            throw new IllegalArgumentException("date is required");
        }
        if (merchant == null || merchant.isBlank()) {
            throw new IllegalArgumentException("merchant is required");
        }
        if (amount == null) {
            throw new IllegalArgumentException("amount is required");
        }
        if (paymentMethod == null) {
            throw new IllegalArgumentException("paymentMethod is required");
        }

        this.date = date;
        this.category = category;
        this.merchant = merchant.trim();
        this.amount = amount;
        this.paymentMethod = paymentMethod;
        this.description = (description == null || description.isBlank()) ? null : description.trim();
    }

    public LocalDate getDate() {
        return date;
    }

    public Category getCategory() {
        return category;
    }

    public String getMerchant() {
        return merchant;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public PaymentMethod getPaymentMethod() {
        return paymentMethod;
    }

    public String getDescription() {
        return description;
    }

    @Override
    public String toString() {
        return "Expenses{" +
                "date=" + date +
                ", category=" + category +
                ", merchant='" + merchant + '\'' +
                ", amount=" + amount +
                ", paymentMethod=" + paymentMethod +
                ", description='" + description + '\'' +
                '}';
    }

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

        private static final Map<String, Category> LOOKUP;

        static {
            Map<String, Category> lookup = new HashMap<>();
            lookup.put(normalize("Education"), EDUCATION);
            lookup.put(normalize("Essential"), ESSENTIAL);
            lookup.put(normalize("Emergency"), EMERGENCY);
            lookup.put(normalize("Food & Drink"), FOOD_AND_DRINK);
            lookup.put(normalize("Entertainment"), ENTERTAINMENT);
            lookup.put(normalize("Transport"), TRANSPORT);
            lookup.put(normalize("Shopping"), SHOPPING);
            lookup.put(normalize("Vices"), VICES);
            lookup.put(normalize("Investment"), INVESTMENT);
            lookup.put(normalize("Spend"), SPEND);
            LOOKUP = Collections.unmodifiableMap(lookup);
        }

        public static Category fromCellValue(String rawValue) {
            if (rawValue == null || rawValue.isBlank()) {
                return null;
            }

            Category category = LOOKUP.get(normalize(rawValue));
            if (category == null) {
                throw new IllegalArgumentException("Unsupported category: " + rawValue);
            }
            return category;
        }

        private static String normalize(String value) {
            return value.trim().toUpperCase(Locale.ROOT).replace("AND", "&").replaceAll("\\s+", " ");
        }
    }

    public enum PaymentMethod {
        CASH,
        BANK;

        public static PaymentMethod fromCellValue(String rawValue) {
            if (rawValue == null || rawValue.isBlank()) {
                return null;
            }

            String normalized = rawValue.trim().toUpperCase(Locale.ROOT);
            return switch (normalized) {
                case "CASH" -> CASH;
                case "BANK" -> BANK;
                default -> throw new IllegalArgumentException("Unsupported payment method: " + rawValue);
            };
        }
    }
}
