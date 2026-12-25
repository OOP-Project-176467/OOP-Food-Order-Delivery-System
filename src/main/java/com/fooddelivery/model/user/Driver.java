package com.fooddelivery.model.user;

public class Driver extends User {
    private String vehicleNumber;
    private boolean isAvailable = false;

    public String getRole() {
        return "Driver";
    }

    Driver() {
        super();
        this.vehicleNumber = "";
    }

    public Driver(String username, String passwordHash, String email, String phone, String vehicleNumber) {
        super(username, passwordHash, email, phone);
        this.vehicleNumber = vehicleNumber;
    }

    public Driver(String userId, String username, String passwordHash, String email, String phone,
                  String vehicleNumber, boolean isAvailable) {
        super(userId, username, passwordHash, email, phone);
        this.vehicleNumber = vehicleNumber;
        this.isAvailable = isAvailable;
    }

    public String getVehicleNumber() { return this.vehicleNumber; }
    public void setVehicleNumber(String vehicleNumber) { this.vehicleNumber = this.vehicleNumber; }

    public boolean getAvailable() { return this.isAvailable; }
    public void setAvailable(boolean isAvailable) { this.isAvailable = isAvailable; }
}
