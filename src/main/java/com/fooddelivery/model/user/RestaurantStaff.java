package com.fooddelivery.model.user;

public class RestaurantStaff extends User {
    private static int staffCount = 0;

    private final String staffId;
    private String role;
    private String restaurantId;

    RestaurantStaff() {
        super();
        this.staffId = nextStaffId();
        this.role = "Staff Not Modified";
    }

    public RestaurantStaff(String username, String passwordHash, String email, String phone, String role) {
        super(username, passwordHash, email, phone);
        this.staffId = nextStaffId();
        this.role = role == null ? "" : role;
    }

    public RestaurantStaff(String userId, String staffId, String username, String passwordHash,
                           String email, String phone, String role) {
        super(userId, username, passwordHash, email, phone);
        if (staffId == null || staffId.isBlank()) {
            this.staffId = nextStaffId();
        } else {
            this.staffId = staffId;
            syncStaffCount(staffId);
        }
        this.role = role == null ? "" : role;
    }

    public RestaurantStaff(String username, String passwordHash, String email, String phone, String role,
                           String restaurantId) {
        this(username, passwordHash, email, phone, role);
        this.restaurantId = restaurantId;
    }

    private static synchronized String nextStaffId() {
        return "STAFF_" + (++staffCount);
    }

    private static synchronized void syncStaffCount(String staffId) {
        staffCount = Math.max(staffCount, extractNumericSuffix(staffId, "STAFF_"));
    }

    @Override
    public String getRole() {
        return "Restaurant " + this.role;
    }

    @Override
    public String getUserType() {
        return TYPE_STAFF;
    }

    public static synchronized int getStaffCount() { return staffCount; }
    public String getStaffId() { return this.staffId; }
    public String getStaffRole() { return this.role; }

    public void setRole(String role) { this.role = role == null ? "" : role; }

    public String getRestaurantId() { return this.restaurantId; }
    public void setRestaurantId(String restaurantId) { this.restaurantId = restaurantId; }

    public boolean hasRestaurant() {
        return this.restaurantId != null && !this.restaurantId.isBlank();
    }
}
