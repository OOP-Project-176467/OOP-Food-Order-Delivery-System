package com.fooddelivery.controller;

import com.fooddelivery.exception.AuthenticationException;
import com.fooddelivery.exception.UserAlreadyExistsException;
import com.fooddelivery.model.user.Admin;
import com.fooddelivery.model.user.Customer;
import com.fooddelivery.model.user.Driver;
import com.fooddelivery.model.user.RestaurantStaff;
import com.fooddelivery.model.user.User;
import com.fooddelivery.service.AppSession;
import com.fooddelivery.service.DataStore;
import com.fooddelivery.util.AlertHelper;
import com.fooddelivery.util.PasswordUtil;
import com.fooddelivery.util.SceneManager;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TextField;

import java.util.regex.Pattern;

/**
 * Controller for AuthView.fxml handling sign-in and registration UI interactions.
 */
public class AuthController {
    public static final String ROLE_CUSTOMER = "Customer";
    public static final String ROLE_DRIVER = "Driver";
    public static final String ROLE_RESTAURANT_STAFF = "Restaurant Staff";

    private static final int MIN_PASSWORD_LENGTH = 6;
    private static final Pattern EMAIL_PATTERN =
            Pattern.compile("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");
    private static final Pattern PHONE_PATTERN =
            Pattern.compile("^\\+?\\d{9,15}$");

    @FXML
    private TabPane authTabPane;

    @FXML
    private Tab loginTab;

    @FXML
    private Tab registerTab;

    @FXML
    private TextField loginUsernameField;

    @FXML
    private PasswordField loginPasswordField;

    @FXML
    private Label loginStatusLabel;

    @FXML
    private Button loginButton;

    @FXML
    private Hyperlink goToRegisterLink;

    @FXML
    private ComboBox<String> registerRoleComboBox;

    @FXML
    private TextField registerUsernameField;

    @FXML
    private TextField registerEmailField;

    @FXML
    private TextField registerPhoneField;

    @FXML
    private Label roleSpecificLabel;

    @FXML
    private TextField roleSpecificField;

    @FXML
    private PasswordField registerPasswordField;

    @FXML
    private PasswordField registerConfirmPasswordField;

    @FXML
    private Label registerStatusLabel;

    @FXML
    private Button registerButton;

    @FXML
    private Hyperlink goToLoginLink;

    @FXML
    public void initialize() {
        registerRoleComboBox.getItems().setAll(ROLE_CUSTOMER, ROLE_DRIVER, ROLE_RESTAURANT_STAFF);
        registerRoleComboBox.setValue(ROLE_CUSTOMER);
        updateRoleSpecificField(ROLE_CUSTOMER);

        registerRoleComboBox.valueProperty().addListener((obs, oldRole, newRole) -> {
            updateRoleSpecificField(newRole);
            hideStatusLabel(registerStatusLabel);
        });

        authTabPane.getSelectionModel().selectedItemProperty().addListener((obs, oldTab, newTab) -> {
            hideStatusLabel(loginStatusLabel);
            hideStatusLabel(registerStatusLabel);
        });

        loginUsernameField.textProperty().addListener((obs, oldVal, newVal) -> hideStatusLabel(loginStatusLabel));
        loginPasswordField.textProperty().addListener((obs, oldVal, newVal) -> hideStatusLabel(loginStatusLabel));

        registerUsernameField.textProperty().addListener((obs, oldVal, newVal) -> hideStatusLabel(registerStatusLabel));
        registerEmailField.textProperty().addListener((obs, oldVal, newVal) -> hideStatusLabel(registerStatusLabel));
        registerPhoneField.textProperty().addListener((obs, oldVal, newVal) -> hideStatusLabel(registerStatusLabel));
        roleSpecificField.textProperty().addListener((obs, oldVal, newVal) -> hideStatusLabel(registerStatusLabel));
        registerPasswordField.textProperty().addListener((obs, oldVal, newVal) -> hideStatusLabel(registerStatusLabel));
        registerConfirmPasswordField.textProperty().addListener((obs, oldVal, newVal) -> hideStatusLabel(registerStatusLabel));
    }

    @FXML
    private void handleLogin() {
        String username = loginUsernameField.getText();
        String password = loginPasswordField.getText();

        String validationError = validateLoginInput(username, password);
        if (validationError != null) {
            showStatusError(loginStatusLabel, validationError);
            AlertHelper.showWarning("Invalid Input", validationError);
            return;
        }

        User user;
        try {
            user = DataStore.getInstance().authenticate(username.trim(), password);
        } catch (AuthenticationException e) {
            showStatusError(loginStatusLabel, e.getMessage());
            AlertHelper.showError("Sign In Failed", e.getMessage());
            return;
        }

        hideStatusLabel(loginStatusLabel);
        AppSession.getInstance().login(user);
        SceneManager.switchScene(getHomeView(user), "Food Order Delivery System - " + user.getRole());
    }

    static String getHomeView(User user) {
        if (user instanceof Customer) {
            return SceneManager.CUSTOMER_MAIN_VIEW;
        }
        if (user instanceof RestaurantStaff) {
            return SceneManager.STAFF_VIEW;
        }
        if (user instanceof Driver) {
            return SceneManager.DRIVER_VIEW;
        }
        if (user instanceof Admin) {
            return SceneManager.ADMIN_VIEW;
        }
        throw new IllegalArgumentException("Unsupported user type: " + user.getClass().getSimpleName());
    }

    @FXML
    private void handleRegister() {
        String role = registerRoleComboBox.getValue();
        String username = registerUsernameField.getText();
        String email = registerEmailField.getText();
        String phone = registerPhoneField.getText();
        String roleSpecificValue = roleSpecificField.getText();
        String password = registerPasswordField.getText();
        String confirmPassword = registerConfirmPasswordField.getText();

        String validationError = validateRegistrationInput(
                role, username, email, phone, roleSpecificValue, password, confirmPassword
        );
        if (validationError != null) {
            showStatusError(registerStatusLabel, validationError);
            AlertHelper.showWarning("Invalid Input", validationError);
            return;
        }

        String trimmedUsername = username.trim();
        User newUser = createUser(role, trimmedUsername, PasswordUtil.hash(password),
                email.trim(), phone.trim(), roleSpecificValue.trim());
        try {
            DataStore.getInstance().registerUser(newUser);
        } catch (UserAlreadyExistsException e) {
            showStatusError(registerStatusLabel, e.getMessage());
            AlertHelper.showError("Registration Failed", e.getMessage());
            return;
        }

        hideStatusLabel(registerStatusLabel);
        AlertHelper.showSuccess(
                "Registration Successful",
                "Account \"" + trimmedUsername + "\" has been created. You can sign in now."
        );

        clearRegisterForm();
        authTabPane.getSelectionModel().select(loginTab);
        loginUsernameField.setText(trimmedUsername);
        loginPasswordField.clear();
    }

    @FXML
    private void handleSwitchToRegister() {
        authTabPane.getSelectionModel().select(registerTab);
    }

    @FXML
    private void handleSwitchToLogin() {
        authTabPane.getSelectionModel().select(loginTab);
    }

    static String validateLoginInput(String username, String password) {
        if (isBlank(username)) {
            return "Please enter your username.";
        }
        if (isBlank(password)) {
            return "Please enter your password.";
        }
        return null;
    }

    static String validateRegistrationInput(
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
        if (isBlank(username)) {
            return "Please enter a username.";
        }
        if (isBlank(email) || !EMAIL_PATTERN.matcher(email.trim()).matches()) {
            return "Please enter a valid email address.";
        }
        if (isBlank(phone) || !PHONE_PATTERN.matcher(phone.trim()).matches()) {
            return "Please enter a valid phone number (9-15 digits).";
        }
        if (isBlank(roleSpecificValue)) {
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

    static User createUser(String role, String username, String passwordHash,
                           String email, String phone, String roleSpecificValue) {
        if (ROLE_DRIVER.equals(role)) {
            return new Driver(username, passwordHash, email, phone, roleSpecificValue);
        }
        if (ROLE_RESTAURANT_STAFF.equals(role)) {
            return new RestaurantStaff(username, passwordHash, email, phone, roleSpecificValue);
        }
        return new Customer(username, passwordHash, email, phone, roleSpecificValue);
    }

    private void updateRoleSpecificField(String role) {
        roleSpecificLabel.setText(getRoleSpecificLabelText(role));
        if (ROLE_DRIVER.equals(role)) {
            roleSpecificField.setPromptText("e.g., 29A-12345");
        } else if (ROLE_RESTAURANT_STAFF.equals(role)) {
            roleSpecificField.setPromptText("e.g., Manager or Chef");
        } else {
            roleSpecificField.setPromptText("Enter your default delivery address");
        }
    }

    private static String getRoleSpecificLabelText(String role) {
        if (ROLE_DRIVER.equals(role)) {
            return "Vehicle Number";
        }
        if (ROLE_RESTAURANT_STAFF.equals(role)) {
            return "Staff Role";
        }
        return "Delivery Address";
    }

    private void clearRegisterForm() {
        registerUsernameField.clear();
        registerEmailField.clear();
        registerPhoneField.clear();
        roleSpecificField.clear();
        registerPasswordField.clear();
        registerConfirmPasswordField.clear();
        registerRoleComboBox.setValue(ROLE_CUSTOMER);
        updateRoleSpecificField(ROLE_CUSTOMER);
    }

    private static void showStatusError(Label label, String message) {
        label.setText(message);
        label.setVisible(true);
        label.setManaged(true);
    }

    private static void hideStatusLabel(Label label) {
        label.setText("");
        label.setVisible(false);
        label.setManaged(false);
    }

    private static boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }
}
