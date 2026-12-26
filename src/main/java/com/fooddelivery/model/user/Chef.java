package com.fooddelivery.model.user;

public class Chef extends RestaurantStaff {
    Chef() {
        super();
    }

    public Chef(String username, String passwordHash, String email, String phone) {
        super(username, passwordHash, email, phone);
    }

    public Chef(String username, String passwordHash, String email, String phone, String restaurantId) {
        super(username, passwordHash, email, phone, restaurantId);
    }

    public Chef(String userId, String username, String passwordHash,
                String email, String phone, String restaurantId) {
        super(userId, username, passwordHash, email, phone, restaurantId);
    }

    @Override
    public String getStaffRole() {
        return "Chef";
    }

    @Override
    public String getUserType() {
        return TYPE_CHEF;
    }

    @Override
    public boolean canMarkCookingDone() {
        return true;
    }

    @Override
    public boolean canRequestMenuChange() {
        return true;
    }
}
