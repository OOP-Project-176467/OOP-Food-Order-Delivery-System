package com.fooddelivery.model.user;

public class RestaurantStaff extends User {
    private static int staffCount = 0;
    private String staffId;
    private String role;
    private String restaurantId;

    public String getRole() {
        return "Restaurant " + this.role;
    }

    RestaurantStaff() {
        super();
        this.role = "Staff Not Modified";
    }

    public RestaurantStaff(String username, String passwordHash, String email, String phone, String role) {
        super(username, passwordHash, email, phone);
        ++staffCount;
        this.staffId = "STAFF_" + staffCount;
        this.role = role;
    }

    public RestaurantStaff(String userId, String staffId, String username, String passwordHash,
                           String email, String phone, String role) {
        super(userId, username, passwordHash, email, phone);
        if (staffId == null || staffId.isBlank()) {
            ++staffCount;
            this.staffId = "STAFF_" + staffCount;
        } else {
            this.staffId = staffId;
            staffCount = Math.max(staffCount, extractNumericSuffix(staffId, "STAFF_"));
        }
        this.role = role;
    }

    public RestaurantStaff(String username, String passwordHash, String email, String phone, String role,
                           String restaurantId) {
        this(username, passwordHash, email, phone, role);
        this.restaurantId = restaurantId;
    }

    public int getStaffCount() { return staffCount; }
    public String getStaffId() { return this.staffId; }
    public String getStaffRole() { return this.role; }

    public void setRole(String role) { this.role = role; }

    public String getRestaurantId() { return this.restaurantId; }
    public void setRestaurantId(String restaurantId) { this.restaurantId = restaurantId; }

    public boolean hasRestaurant() {
        return this.restaurantId != null && !this.restaurantId.isBlank();
    }
}
