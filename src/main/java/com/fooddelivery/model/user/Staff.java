package com.fooddelivery.model.user;

public class Staff extends RestaurantStaff {
    Staff() {
        super();
    }

    public Staff(String username, String passwordHash, String email, String phone) {
        super(username, passwordHash, email, phone);
    }

    public Staff(String username, String passwordHash, String email, String phone, String restaurantId) {
        super(username, passwordHash, email, phone, restaurantId);
    }

    public Staff(String userId, String username, String passwordHash,
                 String email, String phone, String restaurantId) {
        super(userId, username, passwordHash, email, phone, restaurantId);
    }

    @Override
    public String getStaffRole() {
        return "Staff";
    }

    @Override
    public String getUserType() {
        return TYPE_STAFF;
    }

    @Override
    public boolean canAcceptOrRejectOrder() {
        return true;
    }

    @Override
    public boolean canConfirmCookedOrder() {
        return true;
    }

    @Override
    public boolean canRequestMenuChange() {
        return true;
    }
}
