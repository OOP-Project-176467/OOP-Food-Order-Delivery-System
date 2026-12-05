package com.fooddelivery.model.user;

public class RestaurantStaff extends User {
    private static int staffCount = 0;
    private String staffId;
    private String role;

    public String getRole() {
        return "Restaurant " + this.role;
    }

    public RestaurantStaff(String username, String passwordHash, String email, String phone, String role) {
        super(username, passwordHash, email, phone);
        ++staffCount;
        this.staffId = "STAFF_" + staffCount;
        this.role = role;
    }

    public int getStaffCount() { return staffCount; }
}
