package com.fooddelivery.service;

import com.fooddelivery.exception.InvalidOperationException;
import com.fooddelivery.model.user.Admin;
import com.fooddelivery.model.user.User;

import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * System administration: managing user accounts (search, filter, lock/unlock, delete).
 */
public class AdminService {
    public static final String ROLE_ALL = "All roles";
    public static final String ROLE_CUSTOMER = "Customers";
    public static final String ROLE_MANAGER = "Managers";
    public static final String ROLE_STAFF = "Staff";
    public static final String ROLE_CHEF = "Chefs";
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
        this.dataStore.syncFromDatabase();
        User currentTarget = target == null ? null : this.dataStore.findUserById(target.getUserId()).orElse(target);
        checkCanManage(currentAdmin, currentTarget, locked ? "lock" : "unlock");
        currentTarget.setLocked(locked);
        this.dataStore.updateUser(currentTarget);
    }

    public void deleteUser(Admin currentAdmin, User target) throws InvalidOperationException {
        this.dataStore.syncFromDatabase();
        User currentTarget = target == null ? null : this.dataStore.findUserById(target.getUserId()).orElse(target);
        checkCanManage(currentAdmin, currentTarget, "delete");
        if (this.dataStore.hasActiveOrders(currentTarget)) {
            throw new InvalidOperationException("User \"" + currentTarget.getUserName()
                    + "\" still has orders in progress and cannot be deleted");
        }
        this.dataStore.removeUser(currentTarget);
    }

    public List<User> getAllUsers() {
        return this.dataStore.getUsers();
    }

    public List<User> filterUsers(String roleFilter, String keyword) {
        return this.dataStore.getUsers().stream()
                .filter(user -> matchesRole(user, roleFilter))
                .filter(user -> matchesSearch(user, keyword))
                .collect(Collectors.toList());
    }

    public boolean canManageUser(Admin currentAdmin, User target) {
        return currentAdmin != null
                && target != null
                && !Objects.equals(target, currentAdmin)
                && target.canBeManagedByAdmin();
    }

    public static boolean matchesRole(User user, String roleFilter) {
        if (user == null) {
            return false;
        }
        if (roleFilter == null || ROLE_ALL.equals(roleFilter)) {
            return true;
        }
        return switch (roleFilter) {
            case ROLE_CUSTOMER -> User.TYPE_CUSTOMER.equals(user.getUserType());
            case ROLE_MANAGER -> User.TYPE_MANAGER.equals(user.getUserType());
            case ROLE_STAFF -> User.TYPE_STAFF.equals(user.getUserType());
            case ROLE_CHEF -> User.TYPE_CHEF.equals(user.getUserType());
            case ROLE_DRIVER -> User.TYPE_DRIVER.equals(user.getUserType());
            case ROLE_ADMIN -> User.TYPE_ADMIN.equals(user.getUserType());
            default -> true;
        };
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
        if (Objects.equals(target, currentAdmin)) {
            throw new InvalidOperationException("You cannot " + action + " your own account");
        }
        if (!target.canBeManagedByAdmin()) {
            throw new InvalidOperationException("Administrator accounts cannot be " + action
                    + (action.endsWith("e") ? "d" : "ed"));
        }
    }
}
