package com.fooddelivery.model.user;

public class Customer extends User {
    private String deliveryAddress;

    Customer() {
        super();
        this.deliveryAddress = "";
    }

    public Customer(String username, String passwordHash, String email, String phone, String deliveryAddress) {
        super(username, passwordHash, email, phone);
        this.deliveryAddress = deliveryAddress == null ? "" : deliveryAddress;
    }

    public Customer(String userId, String username, String passwordHash, String email, String phone, String deliveryAddress) {
        super(userId, username, passwordHash, email, phone);
        this.deliveryAddress = deliveryAddress == null ? "" : deliveryAddress;
    }

    @Override
    public String getRole() {
        return "Customer";
    }

    @Override
    public String getUserType() {
        return TYPE_CUSTOMER;
    }

    @Override
    public boolean canHaveCart() {
        return true;
    }

    public String getDeliveryAddress() { return this.deliveryAddress; }
    public void setDeliveryAddress(String deliveryAddress) { this.deliveryAddress = deliveryAddress == null ? "" : deliveryAddress; }
}
