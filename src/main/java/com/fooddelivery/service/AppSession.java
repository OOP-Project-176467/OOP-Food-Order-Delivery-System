package com.fooddelivery.service;

import com.fooddelivery.model.order.Cart;
import com.fooddelivery.model.restaurant.Restaurant;
import com.fooddelivery.model.user.User;

public class AppSession {
    private static AppSession instance;

    private User currentUser;
    private Cart currentCart;
    private Restaurant currentRestaurant;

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
        this.currentCart = user.canHaveCart() ? new Cart() : null;
        this.currentRestaurant = null;
    }

    public void logout() {
        this.currentUser = null;
        this.currentCart = null;
        this.currentRestaurant = null;
    }

    public boolean isLoggedIn() {
        return this.currentUser != null;
    }

    public User getCurrentUser() {
        return this.currentUser;
    }

    /** Replaces the cached user reference with a freshly loaded instance of the same user. */
    public void refreshCurrentUser(User updatedUser) {
        if (this.currentUser != null && updatedUser != null
                && this.currentUser.getUserId().equals(updatedUser.getUserId())) {
            this.currentUser = updatedUser;
        }
    }

    public Cart getCurrentCart() {
        return this.currentCart;
    }

    public Restaurant getCurrentRestaurant() {
        return this.currentRestaurant;
    }

    public void setCurrentRestaurant(Restaurant currentRestaurant) {
        this.currentRestaurant = currentRestaurant;
    }
}
