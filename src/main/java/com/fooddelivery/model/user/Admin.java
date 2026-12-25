package com.fooddelivery.model.user;

public class Admin extends User {
    private int adminLevel;

    Admin() {
        super();
        this.adminLevel = 0;
    }

    public Admin(String username, String passwordHash, String email, String phone, int level) {
        super(username, passwordHash, email, phone);
        this.adminLevel = level;
    }

    public Admin(String userId, String username, String passwordHash, String email, String phone, int level) {
        super(userId, username, passwordHash, email, phone);
        this.adminLevel = level;
    }

    @Override
    public String getRole() {
        return "Admin";
    }

    @Override
    public String getUserType() {
        return TYPE_ADMIN;
    }

    @Override
    public boolean canBeManagedByAdmin() {
        return false;
    }

    public int getAdminLevel() { return this.adminLevel; }
    public void setAdminLevel(int level) { this.adminLevel = level; }
}
