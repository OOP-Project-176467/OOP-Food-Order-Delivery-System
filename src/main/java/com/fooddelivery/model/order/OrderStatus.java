package com.fooddelivery.model.order;

import java.util.Locale;

/**
 * Lifecycle states of an {@link Order} with built-in transition rules.
 */
public enum OrderStatus {
    PENDING,
    CONFIRMED,
    PREPARING,
    READY,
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
            case PREPARING -> next == READY;
            case READY -> next == DELIVERING;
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

    public static OrderStatus fromString(String value) {
        if (value == null || value.isBlank()) {
            return PENDING;
        }
        try {
            return OrderStatus.valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Unknown order status: " + value, e);
        }
    }
}
