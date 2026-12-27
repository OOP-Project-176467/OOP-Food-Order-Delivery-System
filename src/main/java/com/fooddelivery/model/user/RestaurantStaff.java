package com.fooddelivery.model.user;

import com.fooddelivery.model.restaurant.Restaurant;

public abstract class RestaurantStaff extends User {
    private String restaurantId;

    protected RestaurantStaff() {
        super();
    }

    protected RestaurantStaff(String username, String passwordHash, String email, String phone) {
        super(username, passwordHash, email, phone);
    }

    protected RestaurantStaff(String username, String passwordHash, String email, String phone, String restaurantId) {
        super(username, passwordHash, email, phone);
        this.restaurantId = restaurantId;
    }

    protected RestaurantStaff(String userId, String username, String passwordHash,
                              String email, String phone, String restaurantId) {
        super(userId, username, passwordHash, email, phone);
        this.restaurantId = restaurantId;
    }

    public abstract String getStaffRole();

    @Override
    public String getRole() {
        return "Restaurant " + getStaffRole();
    }

    public boolean canManageMenu() {
        return false;
    }

    public boolean canRequestMenuChange() {
        return false;
    }

    public boolean canManageStaff() {
        return false;
    }

    public boolean canAcceptOrRejectOrder() {
        return false;
    }

    public boolean canMarkCookingDone() {
        return false;
    }

    public boolean canConfirmCookedOrder() {
        return false;
    }

    public boolean canCreateRestaurant() {
        return false;
    }

    public boolean canViewReviews() {
        return false;
    }

    /** Returns true if this user works at or manages the given restaurant. */
    public boolean belongsToRestaurant(Restaurant restaurant) {
        return restaurant != null
                && this.restaurantId != null
                && this.restaurantId.equals(restaurant.getRestaurantId());
    }

    /** Uses the shared User ID to guarantee globally unique IDs across all staff, chefs, and users. */
    public String getStaffId() {
        return getUserId();
    }

    public String getRestaurantId() { return this.restaurantId; }
    public void setRestaurantId(String restaurantId) { this.restaurantId = restaurantId; }

    public boolean hasRestaurant() {
        return this.restaurantId != null && !this.restaurantId.isBlank();
    }
}
