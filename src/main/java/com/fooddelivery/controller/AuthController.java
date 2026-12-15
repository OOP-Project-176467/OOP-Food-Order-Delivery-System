package com.fooddelivery.controller;

import com.fooddelivery.util.AlertHelper;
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

        hideStatusLabel(loginStatusLabel);

        // TODO: Connect DataStore & AppSession authentication flow (Issue #5)
        AlertHelper.showInfo(
                "Sign In Ready",
                "Sign-in UI validated for user \"" + username.trim() + "\". Backend authentication will be connected in Issue #5."
        );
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

        hideStatusLabel(registerStatusLabel);

        // TODO: Connect DataStore user registration flow (Issue #5)
        String trimmedUsername = username.trim();
        AlertHelper.showSuccess(
                "Registration Ready",
                "Registration UI validated for " + role + " \"" + trimmedUsername + "\". Account persistence will be connected in Issue #5."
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
