package com.expensedatabase.domain;

public record DeliveryResult(String status, Long deliveryId, WeeklyReport report, String message) {
}
