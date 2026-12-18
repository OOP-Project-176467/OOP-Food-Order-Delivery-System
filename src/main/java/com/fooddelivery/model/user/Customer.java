package com.fooddelivery.model.user;
import com.fooddelivery.model.order.Order;
import com.fooddelivery.model.restaurant.Menu;
import com.fooddelivery.model.restaurant.Restaurant;
import com.fooddelivery.model.user.User;
import java.util.List;

public class Customer extends User {
    private String deliveryAddress;
    public String getRole() {
        return "Customer";
    }

    Customer() {
        super();
        this.deliveryAddress = "";
    }

    public Customer(String username, String passwordHash, String email, String phone, String deliveryAddress) {
        super(username, passwordHash, email, phone);
        this.deliveryAddress = deliveryAddress;
    }

    public Customer(String userId, String username, String passwordHash, String email, String phone, String deliveryAddress) {
        super(userId, username, passwordHash, email, phone);
        this.deliveryAddress = deliveryAddress;
    }

    public String getDeliveryAddress() { return this.deliveryAddress; }
    public void setDeliveryAddress(String deliveryAddress) { this.deliveryAddress = deliveryAddress; }
}
