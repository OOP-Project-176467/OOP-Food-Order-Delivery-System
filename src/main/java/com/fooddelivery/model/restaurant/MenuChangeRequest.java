package com.fooddelivery.model.restaurant;

import java.time.LocalDateTime;
import java.util.Locale;
import java.util.Objects;

/**
 * A menu modification request submitted by a {@code Staff} or {@code Chef}
 * for a {@code Manager} to confirm (apply) or reject.
 */
public class MenuChangeRequest {
    public enum ChangeType {
        ADD,
        UPDATE,
        DELETE;

        public static ChangeType fromString(String value) {
            if (value == null || value.isBlank()) {
                throw new IllegalArgumentException("Change type must not be blank");
            }
            return ChangeType.valueOf(value.trim().toUpperCase(Locale.ROOT));
        }
    }

    public enum Status {
        PENDING,
        APPROVED,
        REJECTED;

        public static Status fromString(String value) {
            if (value == null || value.isBlank()) {
                return PENDING;
            }
            return Status.valueOf(value.trim().toUpperCase(Locale.ROOT));
        }
    }

    private static int requestCount = 0;

    private final String requestId;
    private final String restaurantId;
    private final String requestedByUserId;
    private final String requestedByUsername;
    private final String requestedByRole;
    private final ChangeType changeType;
    private final String targetItemId;
    private final String itemName;
    private final String itemDescription;
    private final double itemPrice;
    private final boolean itemAvailable;
    private final String note;
    private Status status;
    private final LocalDateTime createdAt;
    private String reviewedByUsername;
    private LocalDateTime reviewedAt;

    public MenuChangeRequest(
            String restaurantId,
            String requestedByUserId,
            String requestedByUsername,
            String requestedByRole,
            ChangeType changeType,
            String targetItemId,
            String itemName,
            String itemDescription,
            double itemPrice,
            boolean itemAvailable,
            String note
    ) {
        this(
                nextRequestId(),
                restaurantId,
                requestedByUserId,
                requestedByUsername,
                requestedByRole,
                changeType,
                targetItemId,
                itemName,
                itemDescription,
                itemPrice,
                itemAvailable,
                note,
                Status.PENDING,
                LocalDateTime.now(),
                null,
                null
        );
    }

    private MenuChangeRequest(
            String requestId,
            String restaurantId,
            String requestedByUserId,
            String requestedByUsername,
            String requestedByRole,
            ChangeType changeType,
            String targetItemId,
            String itemName,
            String itemDescription,
            double itemPrice,
            boolean itemAvailable,
            String note,
            Status status,
            LocalDateTime createdAt,
            String reviewedByUsername,
            LocalDateTime reviewedAt
    ) {
        if (requestId == null || requestId.isBlank()) {
            throw new IllegalArgumentException("Request ID must not be blank");
        }
        if (restaurantId == null || restaurantId.isBlank()) {
            throw new IllegalArgumentException("Restaurant ID must not be blank");
        }
        if (requestedByUserId == null || requestedByUserId.isBlank()) {
            throw new IllegalArgumentException("Requester user ID must not be blank");
        }
        if (requestedByUsername == null || requestedByUsername.isBlank()) {
            throw new IllegalArgumentException("Requester username must not be blank");
        }
        if (changeType == null) {
            throw new IllegalArgumentException("Change type must not be null");
        }
        if (changeType != ChangeType.ADD && (targetItemId == null || targetItemId.isBlank())) {
            throw new IllegalArgumentException("Target item ID is required for " + changeType);
        }
        if (itemName == null || itemName.isBlank()) {
            throw new IllegalArgumentException("Item name must not be blank");
        }
        if (itemPrice < 0 || Double.isNaN(itemPrice) || Double.isInfinite(itemPrice)) {
            throw new IllegalArgumentException("Item price must be non-negative");
        }

        this.requestId = requestId;
        this.restaurantId = restaurantId;
        this.requestedByUserId = requestedByUserId;
        this.requestedByUsername = requestedByUsername;
        this.requestedByRole = requestedByRole == null ? "" : requestedByRole.trim();
        this.changeType = changeType;
        this.targetItemId = (targetItemId == null || targetItemId.isBlank()) ? null : targetItemId.trim();
        this.itemName = itemName.trim();
        this.itemDescription = itemDescription == null ? "" : itemDescription.trim();
        this.itemPrice = itemPrice;
        this.itemAvailable = itemAvailable;
        this.note = note == null ? "" : note.trim();
        this.status = status == null ? Status.PENDING : status;
        this.createdAt = createdAt == null ? LocalDateTime.now() : createdAt;
        this.reviewedByUsername = reviewedByUsername;
        this.reviewedAt = reviewedAt;
        syncRequestCount(requestId);
    }

    public static MenuChangeRequest reconstitute(
            String requestId,
            String restaurantId,
            String requestedByUserId,
            String requestedByUsername,
            String requestedByRole,
            ChangeType changeType,
            String targetItemId,
            String itemName,
            String itemDescription,
            double itemPrice,
            boolean itemAvailable,
            String note,
            Status status,
            LocalDateTime createdAt,
            String reviewedByUsername,
            LocalDateTime reviewedAt
    ) {
        return new MenuChangeRequest(
                requestId,
                restaurantId,
                requestedByUserId,
                requestedByUsername,
                requestedByRole,
                changeType,
                targetItemId,
                itemName,
                itemDescription,
                itemPrice,
                itemAvailable,
                note,
                status,
                createdAt,
                reviewedByUsername,
                reviewedAt
        );
    }

    private static synchronized String nextRequestId() {
        return "MCR_" + (++requestCount);
    }

    private static synchronized void syncRequestCount(String requestId) {
        if (requestId != null && requestId.startsWith("MCR_")) {
            try {
                requestCount = Math.max(requestCount, Integer.parseInt(requestId.substring("MCR_".length())));
            } catch (NumberFormatException ignored) {
                // Non-numeric custom request IDs leave counter unchanged.
            }
        }
    }

    public void approve(String managerUsername) {
        if (this.status != Status.PENDING) {
            throw new IllegalStateException("Only pending requests can be approved (current status: " + this.status + ")");
        }
        this.status = Status.APPROVED;
        this.reviewedByUsername = managerUsername;
        this.reviewedAt = LocalDateTime.now();
    }

    public void reject(String managerUsername) {
        if (this.status != Status.PENDING) {
            throw new IllegalStateException("Only pending requests can be rejected (current status: " + this.status + ")");
        }
        this.status = Status.REJECTED;
        this.reviewedByUsername = managerUsername;
        this.reviewedAt = LocalDateTime.now();
    }

    public boolean isPending() {
        return this.status == Status.PENDING;
    }

    public String getRequestId() { return this.requestId; }
    public String getRestaurantId() { return this.restaurantId; }
    public String getRequestedByUserId() { return this.requestedByUserId; }
    public String getRequestedByUsername() { return this.requestedByUsername; }
    public String getRequestedByRole() { return this.requestedByRole; }
    public ChangeType getChangeType() { return this.changeType; }
    public String getTargetItemId() { return this.targetItemId; }
    public String getItemName() { return this.itemName; }
    public String getItemDescription() { return this.itemDescription; }
    public double getItemPrice() { return this.itemPrice; }
    public boolean isItemAvailable() { return this.itemAvailable; }
    public String getNote() { return this.note; }
    public Status getStatus() { return this.status; }
    public LocalDateTime getCreatedAt() { return this.createdAt; }
    public String getReviewedByUsername() { return this.reviewedByUsername; }
    public LocalDateTime getReviewedAt() { return this.reviewedAt; }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (!(obj instanceof MenuChangeRequest other)) {
            return false;
        }
        return Objects.equals(this.requestId, other.requestId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(this.requestId);
    }

    @Override
    public String toString() {
        return requestId + " [" + changeType + "] " + itemName + " (" + status + ")";
    }
}
