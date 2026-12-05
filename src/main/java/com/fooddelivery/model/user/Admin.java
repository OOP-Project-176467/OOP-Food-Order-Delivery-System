package com.fooddelivery.model.user;
import com.fooddelivery.model.user.User;

public class Admin extends User {
    private int adminLevel;
    public String getRole() {
        return "Admin";
    }

    Admin(String username, String passwordHash, String email, String phone, int level) {
        super(username, passwordHash, email, phone);
        this.adminLevel = level;
    }

    public int getAdminLevel() { return this.adminLevel; }
}
