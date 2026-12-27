package com.fooddelivery.model.payment;

import java.util.Locale;

/**
 * Processing states of a {@link Payment}.
 */
public enum PaymentStatus {
    PENDING,
    COMPLETED,
    FAILED;

    public static PaymentStatus fromString(String value) {
        if (value == null || value.isBlank()) {
            return PENDING;
        }
        try {
            return PaymentStatus.valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Unknown payment status: " + value, e);
        }
    }
}
