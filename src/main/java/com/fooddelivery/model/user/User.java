package com.fooddelivery.model.user;
public abstract class User {
    private static int userCount = 0;
    private String userId;
    protected String username;
    protected String passwordHash;
    protected String email;
    protected String phone;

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

    @Override
    public String toString() {
        return "[" + getRole() + "] " + userId + " - " + username + " (" + email + " | " + phone + ")";
    }
}
