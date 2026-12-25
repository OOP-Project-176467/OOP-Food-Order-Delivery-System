package com.fooddelivery.service;

import com.fooddelivery.exception.InvalidInputException;
import com.fooddelivery.exception.InvalidOperationException;
import com.fooddelivery.model.restaurant.Restaurant;
import com.fooddelivery.model.user.Admin;
import com.fooddelivery.model.user.User;

/**
 * System administration: managing user accounts and restaurants.
 */
public class AdminService {
    private final DataStore dataStore;

    public AdminService() {
        this(DataStore.getInstance());
    }

    public AdminService(DataStore dataStore) {
        if (dataStore == null) {
            throw new IllegalArgumentException("DataStore must not be null");
        }
        this.dataStore = dataStore;
    }

    public void setUserLocked(Admin currentAdmin, User target, boolean locked) throws InvalidOperationException {
        checkCanManage(currentAdmin, target, locked ? "lock" : "unlock");
        target.setLocked(locked);
        this.dataStore.updateUser(target);
    }

    public void deleteUser(Admin currentAdmin, User target) throws InvalidOperationException {
        checkCanManage(currentAdmin, target, "delete");
        if (this.dataStore.hasActiveOrders(target)) {
            throw new InvalidOperationException("User \"" + target.getUserName()
                    + "\" still has orders in progress and cannot be deleted");
        }
        this.dataStore.removeUser(target);
    }

    public Restaurant addRestaurant(String name, String address) throws InvalidInputException {
        if (name == null || name.isBlank()) {
            throw new InvalidInputException("Restaurant name must not be empty");
        }
        if (address == null || address.isBlank()) {
            throw new InvalidInputException("Restaurant address must not be empty");
        }
        String trimmedName = name.trim();
        boolean duplicate = this.dataStore.getRestaurants().stream()
                .anyMatch(restaurant -> restaurant.getName().equalsIgnoreCase(trimmedName));
        if (duplicate) {
            throw new InvalidInputException("A restaurant named \"" + trimmedName + "\" already exists");
        }
        Restaurant restaurant = new Restaurant(this.dataStore.nextRestaurantId(), trimmedName, address.trim());
        this.dataStore.addRestaurant(restaurant);
        return restaurant;
    }

    public void deleteRestaurant(Restaurant restaurant) throws InvalidOperationException {
        if (restaurant == null) {
            throw new IllegalArgumentException("Restaurant must not be null");
        }
        if (this.dataStore.hasActiveOrders(restaurant)) {
            throw new InvalidOperationException("Restaurant \"" + restaurant.getName()
                    + "\" still has orders in progress and cannot be deleted");
        }
        this.dataStore.removeRestaurant(restaurant);
    }

    private void checkCanManage(Admin currentAdmin, User target, String action) throws InvalidOperationException {
        if (currentAdmin == null || target == null) {
            throw new IllegalArgumentException("Admin and target user must not be null");
        }
        if (target == currentAdmin) {
            throw new InvalidOperationException("You cannot " + action + " your own account");
        }
        if (target instanceof Admin) {
            throw new InvalidOperationException("Administrator accounts cannot be " + action
                    + (action.endsWith("e") ? "d" : "ed"));
        }
    }
}
