package com.fooddelivery.model.order;

import java.util.Locale;

/**
 * Lifecycle states of an {@link Order} with built-in transition rules:
 * PENDING / CONFIRMED -> PREPARING (Staff sends to Chef) -> COOKED (Chef finishes cooking)
 * -> WAITING_FOR_DRIVER (Staff confirms & notifies drivers) -> DELIVERING -> DELIVERED.
 */
public enum OrderStatus {
    PENDING,
    CONFIRMED,
    PREPARING,
    COOKED,
    WAITING_FOR_DRIVER,
    DELIVERING,
    DELIVERED,
    CANCELLED;

    public boolean canTransitionTo(OrderStatus next) {
        if (next == null) {
            return false;
        }
        return switch (this) {
            case PENDING -> next == CONFIRMED || next == PREPARING || next == CANCELLED;
            case CONFIRMED -> next == PREPARING || next == CANCELLED;
            case PREPARING -> next == COOKED;
            case COOKED -> next == WAITING_FOR_DRIVER;
            case WAITING_FOR_DRIVER -> next == DELIVERING;
            case DELIVERING -> next == DELIVERED;
            case DELIVERED, CANCELLED -> false;
        };
    }

    public boolean isActive() {
        return this != DELIVERED && this != CANCELLED;
    }

    public boolean isNew() {
        return this == PENDING || this == CONFIRMED;
    }

    public boolean isKitchenVisible() {
        return this == PREPARING
                || this == COOKED
                || this == WAITING_FOR_DRIVER
                || this == DELIVERING
                || this == DELIVERED;
    }

    public static OrderStatus fromString(String value) {
        if (value == null || value.isBlank()) {
            return PENDING;
        }
        String normalized = value.trim().toUpperCase(Locale.ROOT);
        if ("READY".equals(normalized)) {
            return WAITING_FOR_DRIVER;
        }
        try {
            return OrderStatus.valueOf(normalized);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Unknown order status: " + value, e);
        }
    }
}
