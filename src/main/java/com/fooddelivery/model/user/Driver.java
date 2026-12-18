package com.fooddelivery.model.user;

public class Driver extends User {
    private String vehicleNumer;
    private boolean isAvailable = false;

    public String getRole() {
        return "Driver";
    }

    Driver() {
        super();
        this.vehicleNumer = "";
    }

    public Driver(String username, String passwordHash, String email, String phone, String vehicleNumer) {
        super(username, passwordHash, email, phone);
        this.vehicleNumer = vehicleNumer;
    }

    public Driver(String userId, String username, String passwordHash, String email, String phone,
                  String vehicleNumer, boolean isAvailable) {
        super(userId, username, passwordHash, email, phone);
        this.vehicleNumer = vehicleNumer;
        this.isAvailable = isAvailable;
    }

    public String getVehicleNumer() { return this.vehicleNumer; }
    public void setVehicleNumer(String vehicleNumer) { this.vehicleNumer = vehicleNumer; }

    public boolean getAvailable() { return this.isAvailable; }
    public void setAvailable(boolean isAvailable) { this.isAvailable = isAvailable; }
}
