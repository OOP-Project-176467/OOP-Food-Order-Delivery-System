package com.fooddelivery.service;

import com.fooddelivery.exception.InvalidInputException;
import com.fooddelivery.exception.InvalidOperationException;
import com.fooddelivery.model.restaurant.Restaurant;
import com.fooddelivery.model.user.Admin;
import com.fooddelivery.model.user.Customer;
import com.fooddelivery.model.user.Driver;
import com.fooddelivery.model.user.RestaurantStaff;
import com.fooddelivery.model.user.User;

import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

/**
 * System administration: managing user accounts and restaurants.
 */
public class AdminService {
    public static final String ROLE_ALL = "All roles";
    public static final String ROLE_CUSTOMER = "Customers";
    public static final String ROLE_STAFF = "Restaurant staff";
    public static final String ROLE_DRIVER = "Drivers";
    public static final String ROLE_ADMIN = "Admins";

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

    public List<User> getAllUsers() {
        return this.dataStore.getUsers();
    }

    public List<Restaurant> getAllRestaurants() {
        return this.dataStore.getRestaurants();
    }

    public int countOrdersForRestaurant(Restaurant restaurant) {
        return this.dataStore.findOrdersByRestaurant(restaurant).size();
    }

    public List<User> filterUsers(String roleFilter, String keyword) {
        return this.dataStore.getUsers().stream()
                .filter(user -> matchesRole(user, roleFilter))
                .filter(user -> matchesSearch(user, keyword))
                .collect(Collectors.toList());
    }

    public boolean canManageUser(Admin currentAdmin, User target) {
        return currentAdmin != null && target != null && target != currentAdmin && !(target instanceof Admin);
    }

    public static boolean matchesRole(User user, String roleFilter) {
        if (user == null) {
            return false;
        }
        if (roleFilter == null || ROLE_ALL.equals(roleFilter)) {
            return true;
        }
        switch (roleFilter) {
            case ROLE_CUSTOMER:
                return user instanceof Customer;
            case ROLE_STAFF:
                return user instanceof RestaurantStaff;
            case ROLE_DRIVER:
                return user instanceof Driver;
            case ROLE_ADMIN:
                return user instanceof Admin;
            default:
                return true;
        }
    }

    public static boolean matchesSearch(User user, String keyword) {
        if (user == null) {
            return false;
        }
        if (keyword == null || keyword.isBlank()) {
            return true;
        }
        String key = keyword.trim().toLowerCase(Locale.ROOT);
        return user.getUserName().toLowerCase(Locale.ROOT).contains(key)
                || (user.getEmail() != null && user.getEmail().toLowerCase(Locale.ROOT).contains(key));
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
