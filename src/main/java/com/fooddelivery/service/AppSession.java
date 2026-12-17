package com.fooddelivery.service;

import com.fooddelivery.model.order.Cart;
import com.fooddelivery.model.user.Customer;
import com.fooddelivery.model.user.User;

public class AppSession {
    private static AppSession instance;

    private User currentUser;
    private Cart currentCart;

    AppSession() {
    }

    public static synchronized AppSession getInstance() {
        if (instance == null) {
            instance = new AppSession();
        }
        return instance;
    }

    public void login(User user) {
        if (user == null) {
            throw new IllegalArgumentException("User must not be null");
        }
        this.currentUser = user;
        this.currentCart = (user instanceof Customer) ? new Cart() : null;
    }

    public void logout() {
        this.currentUser = null;
        this.currentCart = null;
    }

    public boolean isLoggedIn() {
        return this.currentUser != null;
    }

    public User getCurrentUser() {
        return this.currentUser;
    }

    public Cart getCurrentCart() {
        return this.currentCart;
    }
}
