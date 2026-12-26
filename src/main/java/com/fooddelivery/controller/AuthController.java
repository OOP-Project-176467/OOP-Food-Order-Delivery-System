package com.fooddelivery.controller;

import com.fooddelivery.exception.AuthenticationException;
import com.fooddelivery.exception.InvalidInputException;
import com.fooddelivery.exception.UserAlreadyExistsException;
import com.fooddelivery.model.user.User;
import com.fooddelivery.service.AppSession;
import com.fooddelivery.service.AuthService;
import com.fooddelivery.util.AlertHelper;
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
import javafx.scene.layout.VBox;

/**
 * Controller for AuthView.fxml handling sign-in and registration UI interactions.
 */
public class AuthController {
    private final AuthService authService = new AuthService();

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
    private VBox roleSpecificBox;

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
        registerRoleComboBox.getItems().setAll(
                AuthService.ROLE_CUSTOMER,
                AuthService.ROLE_DRIVER,
                AuthService.ROLE_MANAGER
        );
        registerRoleComboBox.setValue(AuthService.ROLE_CUSTOMER);
        updateRoleSpecificField(AuthService.ROLE_CUSTOMER);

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
        User user;
        try {
            user = this.authService.login(loginUsernameField.getText(), loginPasswordField.getText());
        } catch (InvalidInputException e) {
            showStatusError(loginStatusLabel, e.getMessage());
            AlertHelper.showWarning("Invalid Input", e.getMessage());
            return;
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
        if (user == null) {
            throw new IllegalArgumentException("User must not be null");
        }
        return switch (user.getUserType()) {
            case User.TYPE_CUSTOMER -> SceneManager.CUSTOMER_MAIN_VIEW;
            case User.TYPE_MANAGER, User.TYPE_STAFF, User.TYPE_CHEF -> SceneManager.STAFF_VIEW;
            case User.TYPE_DRIVER -> SceneManager.DRIVER_VIEW;
            case User.TYPE_ADMIN -> SceneManager.ADMIN_VIEW;
            default -> throw new IllegalArgumentException("Unsupported user type: " + user.getClass().getSimpleName());
        };
    }

    @FXML
    private void handleRegister() {
        User newUser;
        try {
            newUser = this.authService.register(
                    registerRoleComboBox.getValue(),
                    registerUsernameField.getText(),
                    registerEmailField.getText(),
                    registerPhoneField.getText(),
                    roleSpecificField.getText(),
                    registerPasswordField.getText(),
                    registerConfirmPasswordField.getText()
            );
        } catch (InvalidInputException e) {
            showStatusError(registerStatusLabel, e.getMessage());
            AlertHelper.showWarning("Invalid Input", e.getMessage());
            return;
        } catch (UserAlreadyExistsException e) {
            showStatusError(registerStatusLabel, e.getMessage());
            AlertHelper.showError("Registration Failed", e.getMessage());
            return;
        }

        hideStatusLabel(registerStatusLabel);
        AlertHelper.showSuccess(
                "Registration Successful",
                "Account \"" + newUser.getUserName() + "\" has been created. You can sign in now."
        );

        clearRegisterForm();
        authTabPane.getSelectionModel().select(loginTab);
        loginUsernameField.setText(newUser.getUserName());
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

    private void updateRoleSpecificField(String role) {
        boolean required = AuthService.requiresRoleSpecificValue(role);
        if (roleSpecificBox != null) {
            roleSpecificBox.setVisible(required);
            roleSpecificBox.setManaged(required);
        }
        if (!required) {
            roleSpecificField.clear();
            return;
        }
        roleSpecificLabel.setText(AuthService.getRoleSpecificLabelText(role));
        if (AuthService.ROLE_DRIVER.equals(role)) {
            roleSpecificField.setPromptText("e.g., 29A-12345");
        } else {
            roleSpecificField.setPromptText("Enter your default delivery address");
        }
    }

    private void clearRegisterForm() {
        registerUsernameField.clear();
        registerEmailField.clear();
        registerPhoneField.clear();
        roleSpecificField.clear();
        registerPasswordField.clear();
        registerConfirmPasswordField.clear();
        registerRoleComboBox.setValue(AuthService.ROLE_CUSTOMER);
        updateRoleSpecificField(AuthService.ROLE_CUSTOMER);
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
}
