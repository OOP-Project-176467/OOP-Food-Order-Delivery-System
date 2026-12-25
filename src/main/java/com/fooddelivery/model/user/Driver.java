package com.fooddelivery.model.user;

public class Driver extends User {
    private String vehicleNumber;
    private boolean available = false;

    Driver() {
        super();
        this.vehicleNumber = "";
    }

    public Driver(String username, String passwordHash, String email, String phone, String vehicleNumber) {
        super(username, passwordHash, email, phone);
        this.vehicleNumber = vehicleNumber == null ? "" : vehicleNumber;
    }

    public Driver(String userId, String username, String passwordHash, String email, String phone,
                  String vehicleNumber, boolean available) {
        super(userId, username, passwordHash, email, phone);
        this.vehicleNumber = vehicleNumber == null ? "" : vehicleNumber;
        this.available = available;
    }

    @Override
    public String getRole() {
        return "Driver";
    }

    @Override
    public String getUserType() {
        return TYPE_DRIVER;
    }

    public String getVehicleNumber() { return this.vehicleNumber; }
    public void setVehicleNumber(String vehicleNumber) { this.vehicleNumber = vehicleNumber == null ? "" : vehicleNumber; }

    public boolean isAvailable() { return this.available; }
    public void setAvailable(boolean available) { this.available = available; }
}
