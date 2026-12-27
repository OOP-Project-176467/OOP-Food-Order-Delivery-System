package com.fooddelivery.service;

import com.fooddelivery.exception.InvalidInputException;
import com.fooddelivery.exception.InvalidOperationException;
import com.fooddelivery.exception.UserAlreadyExistsException;
import com.fooddelivery.model.restaurant.Restaurant;
import com.fooddelivery.model.user.Chef;
import com.fooddelivery.model.user.Manager;
import com.fooddelivery.model.user.RestaurantStaff;
import com.fooddelivery.model.user.Staff;
import com.fooddelivery.model.user.User;
import com.fooddelivery.util.PasswordUtil;

import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * Manager-only service for provisioning and managing Staff (staff_&lt;id&gt;) and Chef (chef_&lt;id&gt;)
 * accounts for any restaurant owned by the manager, using the shared User ID sequence
 * (USER_&lt;id&gt; + staff_&lt;id&gt;/chef_&lt;id&gt;) and default password {@code 123456}.
 */
public class StaffManagementService {
    public static final String ACCOUNT_TYPE_STAFF = "Staff";
    public static final String ACCOUNT_TYPE_CHEF = "Chef";

    public static final String FILTER_ALL = "All team";
    public static final String FILTER_STAFF = "Staff";
    public static final String FILTER_CHEF = "Chefs";

    public static final String DEFAULT_STAFF_PASSWORD = DataStore.DEFAULT_PASSWORD;
    private static final String STAFF_USERNAME_PREFIX = "staff";
    private static final String CHEF_USERNAME_PREFIX = "chef";
    private static final String DEFAULT_EMAIL_DOMAIN = "@fooddelivery.com";

    private final DataStore dataStore;

    public StaffManagementService() {
        this(DataStore.getInstance());
    }

    public StaffManagementService(DataStore dataStore) {
        if (dataStore == null) {
            throw new IllegalArgumentException("DataStore must not be null");
        }
        this.dataStore = dataStore;
    }

    public String previewNextUsername(String accountType) {
        return this.dataStore.nextUsernameWithPrefix(resolveUsernamePrefix(accountType));
    }

    public Staff createStaffAccount(Manager manager, Restaurant restaurant, String email, String phone)
            throws InvalidInputException, InvalidOperationException, UserAlreadyExistsException {
        return (Staff) provisionAccount(manager, restaurant, ACCOUNT_TYPE_STAFF, email, phone);
    }

    public Chef createChefAccount(Manager manager, Restaurant restaurant, String email, String phone)
            throws InvalidInputException, InvalidOperationException, UserAlreadyExistsException {
        return (Chef) provisionAccount(manager, restaurant, ACCOUNT_TYPE_CHEF, email, phone);
    }

    public RestaurantStaff provisionAccount(Manager manager, Restaurant restaurant,
                                            String accountType, String email, String phone)
            throws InvalidInputException, InvalidOperationException, UserAlreadyExistsException {
        requireAuthorizedManagerForRestaurant(manager, restaurant);

        if (!ACCOUNT_TYPE_STAFF.equals(accountType) && !ACCOUNT_TYPE_CHEF.equals(accountType)) {
            throw new InvalidInputException("Account type must be either Staff or Chef.");
        }

        String normalizedEmail = email == null ? "" : email.trim();
        if (!normalizedEmail.isEmpty() && !AuthService.isValidEmail(normalizedEmail)) {
            throw new InvalidInputException("Please enter a valid email address or leave it blank.");
        }

        String normalizedPhone = phone == null ? "" : phone.trim();
        if (!normalizedPhone.isEmpty() && !AuthService.isValidPhone(normalizedPhone)) {
            throw new InvalidInputException("Please enter a valid phone number (9-15 digits) or leave it blank.");
        }

        String prefix = resolveUsernamePrefix(accountType);
        int sharedId = this.dataStore.nextUserNumericId(prefix);
        String userId = "USER_" + sharedId;
        String username = prefix + "_" + sharedId;
        String resolvedEmail = normalizedEmail.isEmpty() ? username + DEFAULT_EMAIL_DOMAIN : normalizedEmail;
        String passwordHash = PasswordUtil.hash(DEFAULT_STAFF_PASSWORD);

        RestaurantStaff account = ACCOUNT_TYPE_STAFF.equals(accountType)
                ? new Staff(userId, username, passwordHash, resolvedEmail, normalizedPhone, restaurant.getRestaurantId())
                : new Chef(userId, username, passwordHash, resolvedEmail, normalizedPhone, restaurant.getRestaurantId());

        this.dataStore.registerUser(account);
        return account;
    }

    public List<RestaurantStaff> getManagedTeam(Manager manager, Restaurant restaurant, String roleFilter) {
        if (manager == null || !manager.canManageStaff() || restaurant == null || !restaurant.isManagedBy(manager)) {
            return List.of();
        }
        return this.dataStore.findStaffByRestaurant(restaurant.getRestaurantId()).stream()
                .filter(member -> !member.canManageStaff())
                .filter(member -> matchesFilter(member, roleFilter))
                .collect(Collectors.toList());
    }

    public boolean canManageAccount(Manager manager, RestaurantStaff target) {
        if (manager == null || target == null || !manager.canManageStaff()
                || Objects.equals(manager, target) || target.canManageStaff() || !target.hasRestaurant()) {
            return false;
        }
        return this.dataStore.findRestaurantById(target.getRestaurantId())
                .map(restaurant -> restaurant.isManagedBy(manager))
                .orElse(false);
    }

    public void setAccountLocked(Manager manager, RestaurantStaff target, boolean locked)
            throws InvalidOperationException {
        this.dataStore.syncFromDatabase();
        RestaurantStaff currentTarget = resolveStaff(target);
        requireManageableTarget(manager, currentTarget, locked ? "lock" : "unlock");
        currentTarget.setLocked(locked);
        this.dataStore.updateUser(currentTarget);
    }

    public void resetPasswordToDefault(Manager manager, RestaurantStaff target)
            throws InvalidOperationException {
        this.dataStore.syncFromDatabase();
        RestaurantStaff currentTarget = resolveStaff(target);
        requireManageableTarget(manager, currentTarget, "reset password for");
        currentTarget.setPasswordHash(PasswordUtil.hash(DEFAULT_STAFF_PASSWORD));
        this.dataStore.updateUser(currentTarget);
    }

    public void deleteAccount(Manager manager, RestaurantStaff target)
            throws InvalidOperationException {
        this.dataStore.syncFromDatabase();
        RestaurantStaff currentTarget = resolveStaff(target);
        requireManageableTarget(manager, currentTarget, "delete");
        this.dataStore.removeUser(currentTarget);
    }

    private RestaurantStaff resolveStaff(RestaurantStaff target) {
        if (target == null) {
            return null;
        }
        return this.dataStore.findUserById(target.getUserId())
                .filter(RestaurantStaff.class::isInstance)
                .map(RestaurantStaff.class::cast)
                .orElse(target);
    }

    public static boolean matchesFilter(RestaurantStaff member, String roleFilter) {
        if (member == null) {
            return false;
        }
        if (roleFilter == null || FILTER_ALL.equals(roleFilter)) {
            return true;
        }
        return switch (roleFilter) {
            case FILTER_STAFF -> User.TYPE_STAFF.equals(member.getUserType());
            case FILTER_CHEF -> User.TYPE_CHEF.equals(member.getUserType());
            default -> true;
        };
    }

    private static String resolveUsernamePrefix(String accountType) {
        if (ACCOUNT_TYPE_STAFF.equals(accountType)) {
            return STAFF_USERNAME_PREFIX;
        }
        if (ACCOUNT_TYPE_CHEF.equals(accountType)) {
            return CHEF_USERNAME_PREFIX;
        }
        throw new IllegalArgumentException("Unsupported staff account type: " + accountType);
    }

    private void requireAuthorizedManagerForRestaurant(Manager manager, Restaurant restaurant)
            throws InvalidOperationException {
        if (manager == null || !manager.canManageStaff()) {
            throw new InvalidOperationException("Only restaurant managers can manage staff and chef accounts.");
        }
        if (restaurant == null || this.dataStore.findRestaurantById(restaurant.getRestaurantId()).isEmpty()) {
            throw new InvalidOperationException("Create a restaurant before adding staff or chef accounts.");
        }
        if (!restaurant.isManagedBy(manager)) {
            throw new InvalidOperationException("You can only manage staff and chef accounts for restaurants you own.");
        }
    }

    private void requireManageableTarget(Manager manager, RestaurantStaff target, String action)
            throws InvalidOperationException {
        if (manager == null || !manager.canManageStaff()) {
            throw new InvalidOperationException("Only restaurant managers can manage staff and chef accounts.");
        }
        if (target == null) {
            throw new IllegalArgumentException("Target account must not be null");
        }
        if (!canManageAccount(manager, target)) {
            throw new InvalidOperationException("You cannot " + action + " account \"" + target.getUserName() + "\".");
        }
    }
}
