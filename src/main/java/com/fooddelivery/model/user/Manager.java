package com.fooddelivery.model.user;

import com.fooddelivery.model.restaurant.Restaurant;

public class Manager extends RestaurantStaff {
    Manager() {
        super();
    }

    public Manager(String username, String passwordHash, String email, String phone) {
        super(username, passwordHash, email, phone);
    }

    public Manager(String userId, String username, String passwordHash, String email, String phone) {
        super(userId, username, passwordHash, email, phone, null);
    }

    @Override
    public String getStaffRole() {
        return "Manager";
    }

    @Override
    public String getUserType() {
        return TYPE_MANAGER;
    }

    @Override
    public boolean canManageMenu() {
        return true;
    }

    @Override
    public boolean canManageStaff() {
        return true;
    }

    @Override
    public boolean canCreateRestaurant() {
        return true;
    }

    @Override
    public boolean canViewReviews() {
        return true;
    }

    @Override
    public boolean belongsToRestaurant(Restaurant restaurant) {
        return restaurant != null && restaurant.isManagedBy(this);
    }
}
