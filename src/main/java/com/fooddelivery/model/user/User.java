package com.fooddelivery.model.user;
public abstract class User {
    private static int userCount = 0;
    private String userId;
    private String username;
    private String passwordHash;
    protected String email;
    protected String phone;
    private boolean locked = false;

    public User() {
        this("Unknown", "", "", "");
    }

    public User(String username, String passwordHash, String email, String phone) {
        ++userCount;
        this.userId = "USER_" + userCount;
        this.username = username;
        this.email = email;
        this.phone = phone;
        this.passwordHash = passwordHash;
    }

    public abstract String getRole();
    public String getUserId() { return this.userId; }

    public static int getUserCount() { return userCount; }

    public String getUserName() { return this.username; }
    public void setUsername(String username) { this.username = username; }

    public String getPasswordHash() { return this.passwordHash; }
    public void setPasswordHash(String passwordHash) { this.passwordHash = passwordHash; }

    public String getEmail() { return this.email; }
    public void setEmail(String email) { this.email = email; }

    public String getPhone() { return phone; }
    public void setPhone (String phone) { this.phone = phone; }

    public boolean isLocked() { return this.locked; }
    public void setLocked(boolean locked) { this.locked = locked; }

    @Override
    public String toString() {
        return "[" + getRole() + "] " + userId + " - " + username + " (" + email + " | " + phone + ")";
    }
}
