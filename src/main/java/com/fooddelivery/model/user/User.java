package com.fooddelivery.model.user;

import java.util.Objects;

public abstract class User {
    public static final String TYPE_CUSTOMER = "CUSTOMER";
    public static final String TYPE_MANAGER = "MANAGER";
    public static final String TYPE_STAFF = "STAFF";
    public static final String TYPE_CHEF = "CHEF";
    public static final String TYPE_RESTAURANT_STAFF = "RESTAURANT_STAFF";
    public static final String TYPE_DRIVER = "DRIVER";
    public static final String TYPE_ADMIN = "ADMIN";

    private static int userCount = 0;

    private final String userId;
    private String username;
    private String passwordHash;
    private String email;
    private String phone;
    private boolean locked = false;

    public User() {
        this("Unknown", "", "", "");
    }

    public User(String username, String passwordHash, String email, String phone) {
        this.userId = nextUserId();
        this.username = validateUsername(username);
        this.passwordHash = passwordHash == null ? "" : passwordHash;
        this.email = email == null ? "" : email;
        this.phone = phone == null ? "" : phone;
    }

    protected User(String userId, String username, String passwordHash, String email, String phone) {
        if (userId == null || userId.isBlank()) {
            throw new IllegalArgumentException("User ID must not be blank");
        }
        this.userId = userId;
        this.username = validateUsername(username);
        this.passwordHash = passwordHash == null ? "" : passwordHash;
        this.email = email == null ? "" : email;
        this.phone = phone == null ? "" : phone;
        syncUserCount(userId);
    }

    private static synchronized String nextUserId() {
        return "USER_" + (++userCount);
    }

    private static synchronized void syncUserCount(String userId) {
        userCount = Math.max(userCount, extractNumericSuffix(userId, "USER_"));
    }

    private static String validateUsername(String username) {
        if (username == null || username.isBlank()) {
            throw new IllegalArgumentException("Username must not be blank");
        }
        return username;
    }

    protected static int extractNumericSuffix(String id, String prefix) {
        if (id == null || !id.startsWith(prefix)) {
            return 0;
        }
        try {
            return Integer.parseInt(id.substring(prefix.length()));
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    public abstract String getRole();

    public abstract String getUserType();

    public boolean canBeManagedByAdmin() {
        return true;
    }

    public boolean canHaveCart() {
        return false;
    }

    public String getUserId() { return this.userId; }

    public static synchronized int getUserCount() { return userCount; }

    public String getUserName() { return this.username; }
    public void setUsername(String username) { this.username = validateUsername(username); }

    public String getPasswordHash() { return this.passwordHash; }
    public void setPasswordHash(String passwordHash) { this.passwordHash = passwordHash == null ? "" : passwordHash; }

    public String getEmail() { return this.email; }
    public void setEmail(String email) { this.email = email == null ? "" : email; }

    public String getPhone() { return this.phone; }
    public void setPhone(String phone) { this.phone = phone == null ? "" : phone; }

    public boolean isLocked() { return this.locked; }
    public void setLocked(boolean locked) { this.locked = locked; }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (!(obj instanceof User other)) {
            return false;
        }
        return Objects.equals(this.userId, other.userId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(this.userId);
    }

    @Override
    public String toString() {
        return "[" + getRole() + "] " + userId + " - " + username + " (" + email + " | " + phone + ")";
    }
}
