package com.fooddelivery.model.user;

public class Admin extends User {
    Admin() {
        super();
    }

    public Admin(String username, String passwordHash, String email, String phone) {
        super(username, passwordHash, email, phone);
    }

    public Admin(String userId, String username, String passwordHash, String email, String phone) {
        super(userId, username, passwordHash, email, phone);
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
}
