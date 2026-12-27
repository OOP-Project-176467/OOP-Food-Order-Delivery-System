package com.fooddelivery.service;

import com.fooddelivery.exception.AuthenticationException;
import com.fooddelivery.exception.InvalidInputException;
import com.fooddelivery.exception.UserAlreadyExistsException;
import com.fooddelivery.model.user.Customer;
import com.fooddelivery.model.user.Driver;
import com.fooddelivery.model.user.Manager;
import com.fooddelivery.model.user.User;
import com.fooddelivery.util.PasswordUtil;

import java.util.regex.Pattern;

/**
 * Handles user authentication, self-service account registration (Customer, Driver, Manager),
 * input validation, and user creation.
 */
public class AuthService {
    public static final String ROLE_CUSTOMER = "Customer";
    public static final String ROLE_DRIVER = "Driver";
    public static final String ROLE_MANAGER = "Manager";

    public static final int MIN_PASSWORD_LENGTH = 6;
    private static final Pattern EMAIL_PATTERN =
            Pattern.compile("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");
    private static final Pattern PHONE_PATTERN =
            Pattern.compile("^\\+?\\d{9,15}$");

    private final DataStore dataStore;

    public AuthService() {
        this(DataStore.getInstance());
    }

    public AuthService(DataStore dataStore) {
        if (dataStore == null) {
            throw new IllegalArgumentException("DataStore must not be null");
        }
        this.dataStore = dataStore;
    }

    public User login(String username, String password) throws InvalidInputException, AuthenticationException {
        String validationError = validateLoginInput(username, password);
        if (validationError != null) {
            throw new InvalidInputException(validationError);
        }
        return this.dataStore.authenticate(username.trim(), password);
    }

    public User register(
            String role,
            String username,
            String email,
            String phone,
            String roleSpecificValue,
            String password,
            String confirmPassword
    ) throws InvalidInputException, UserAlreadyExistsException {
        String validationError = validateRegistrationInput(
                role, username, email, phone, roleSpecificValue, password, confirmPassword
        );
        if (validationError != null) {
            throw new InvalidInputException(validationError);
        }

        this.dataStore.syncFromDatabase();
        String normalizedRoleSpecific = roleSpecificValue == null ? "" : roleSpecificValue.trim();
        User newUser = createUser(
                role,
                username.trim(),
                PasswordUtil.hash(password),
                email.trim(),
                phone.trim(),
                normalizedRoleSpecific
        );
        this.dataStore.registerUser(newUser);
        return newUser;
    }

    public static boolean isRegistrableRole(String role) {
        return ROLE_CUSTOMER.equals(role)
                || ROLE_DRIVER.equals(role)
                || ROLE_MANAGER.equals(role);
    }

    public static boolean requiresRoleSpecificValue(String role) {
        return ROLE_CUSTOMER.equals(role) || ROLE_DRIVER.equals(role);
    }

    public static boolean isValidEmail(String email) {
        return !isBlank(email) && EMAIL_PATTERN.matcher(email.trim()).matches();
    }

    public static boolean isValidPhone(String phone) {
        return !isBlank(phone) && PHONE_PATTERN.matcher(phone.trim()).matches();
    }

    public static String validateLoginInput(String username, String password) {
        if (isBlank(username)) {
            return "Please enter your username.";
        }
        if (isBlank(password)) {
            return "Please enter your password.";
        }
        return null;
    }

    public static String validateRegistrationInput(
            String role,
            String username,
            String email,
            String phone,
            String roleSpecificValue,
            String password,
            String confirmPassword
    ) {
        if (isBlank(role)) {
            return "Please select an account role.";
        }
        if (!isRegistrableRole(role)) {
            return "Only Customer, Driver, and Manager accounts can be registered here.";
        }
        if (isBlank(username)) {
            return "Please enter a username.";
        }
        if (!isValidEmail(email)) {
            return "Please enter a valid email address.";
        }
        if (!isValidPhone(phone)) {
            return "Please enter a valid phone number (9-15 digits).";
        }
        if (requiresRoleSpecificValue(role) && isBlank(roleSpecificValue)) {
            return "Please enter your " + getRoleSpecificLabelText(role).toLowerCase() + ".";
        }
        if (password == null || password.length() < MIN_PASSWORD_LENGTH) {
            return "Password must be at least " + MIN_PASSWORD_LENGTH + " characters long.";
        }
        if (!password.equals(confirmPassword)) {
            return "Passwords do not match.";
        }
        return null;
    }

    public static User createUser(
            String role,
            String username,
            String passwordHash,
            String email,
            String phone,
            String roleSpecificValue
    ) {
        if (ROLE_CUSTOMER.equals(role)) {
            return new Customer(username, passwordHash, email, phone, roleSpecificValue);
        }
        if (ROLE_DRIVER.equals(role)) {
            return new Driver(username, passwordHash, email, phone, roleSpecificValue);
        }
        if (ROLE_MANAGER.equals(role)) {
            return new Manager(username, passwordHash, email, phone);
        }
        throw new IllegalArgumentException("Unsupported registration role: " + role);
    }

    public static String getRoleSpecificLabelText(String role) {
        if (ROLE_DRIVER.equals(role)) {
            return "Vehicle Number";
        }
        if (ROLE_MANAGER.equals(role)) {
            return "";
        }
        return "Delivery Address";
    }

    private static boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }
}
