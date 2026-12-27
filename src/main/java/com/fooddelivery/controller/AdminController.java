package com.fooddelivery.controller;

import com.fooddelivery.MainApp;
import com.fooddelivery.exception.InvalidOperationException;
import com.fooddelivery.model.user.Admin;
import com.fooddelivery.model.user.User;
import com.fooddelivery.service.AdminService;
import com.fooddelivery.service.AppSession;
import com.fooddelivery.service.DataStore;
import com.fooddelivery.util.AlertHelper;
import com.fooddelivery.util.SceneManager;
import com.fooddelivery.util.StatusBadge;
import com.fooddelivery.util.ViewRefresher;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;

import java.util.List;
import java.util.Objects;

/**
 * Controller for AdminView.fxml: manages user accounts (search, filter, lock/unlock, delete).
 */
public class AdminController {
    static final String STATUS_ACTIVE = "ACTIVE";
    static final String STATUS_LOCKED = "LOCKED";

    @FXML private BorderPane rootPane;
    @FXML private Label welcomeLabel;
    @FXML private Label summaryChip;

    @FXML private Label userCountLabel;
    @FXML private TextField userSearchField;
    @FXML private ComboBox<String> roleFilterComboBox;
    @FXML private TableView<User> usersTable;
    @FXML private TableColumn<User, String> userIdColumn;
    @FXML private TableColumn<User, String> usernameColumn;
    @FXML private TableColumn<User, String> roleColumn;
    @FXML private TableColumn<User, String> emailColumn;
    @FXML private TableColumn<User, String> phoneColumn;
    @FXML private TableColumn<User, String> accountStatusColumn;
    @FXML private Label userHintLabel;
    @FXML private Button lockUserButton;
    @FXML private Button deleteUserButton;

    private final AdminService adminService = new AdminService();
    private final ObservableList<User> users = FXCollections.observableArrayList();
    private Admin admin;

    @FXML
    public void initialize() {
        User user = AppSession.getInstance().getCurrentUser();
        if (!(user instanceof Admin)) {
            AppSession.getInstance().logout();
            SceneManager.switchScene(SceneManager.AUTH_VIEW, MainApp.APP_TITLE + " - Sign In");
            return;
        }
        admin = (Admin) user;
        welcomeLabel.setText("Administrator • " + admin.getUserName());

        setupUsersTable();
        refreshUsers();
        ViewRefresher.attach(rootPane, this::refreshLiveUsers);
    }

    private void refreshLiveUsers() {
        if (DataStore.getInstance().syncFromDatabase()) {
            refreshUsers();
        }
    }

    private void setupUsersTable() {
        roleFilterComboBox.getItems().setAll(
                AdminService.ROLE_ALL,
                AdminService.ROLE_CUSTOMER,
                AdminService.ROLE_MANAGER,
                AdminService.ROLE_STAFF,
                AdminService.ROLE_CHEF,
                AdminService.ROLE_DRIVER,
                AdminService.ROLE_ADMIN
        );
        roleFilterComboBox.setValue(AdminService.ROLE_ALL);
        roleFilterComboBox.valueProperty().addListener((obs, oldValue, newValue) -> refreshUsers());
        userSearchField.textProperty().addListener((obs, oldValue, newValue) -> refreshUsers());

        usersTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        userIdColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getUserId()));
        usernameColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getUserName()
                + (Objects.equals(c.getValue(), admin) ? " (you)" : "")));
        roleColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getRole()));
        emailColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getEmail()));
        phoneColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getPhone()));
        accountStatusColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(
                c.getValue().isLocked() ? STATUS_LOCKED : STATUS_ACTIVE));
        accountStatusColumn.setCellFactory(column -> new StatusBadge.Cell<>());

        usersTable.setItems(users);
        usersTable.getSelectionModel().selectedItemProperty().addListener((obs, oldUser, newUser) -> updateUserButtons());
    }

    private void refreshUsers() {
        DataStore.getInstance().findUserById(admin.getUserId())
                .filter(Admin.class::isInstance)
                .map(Admin.class::cast)
                .ifPresent(freshAdmin -> {
                    admin = freshAdmin;
                    AppSession.getInstance().refreshCurrentUser(freshAdmin);
                });

        User selected = usersTable.getSelectionModel().getSelectedItem();
        String selectedUserId = selected == null ? null : selected.getUserId();
        List<User> all = adminService.getAllUsers();
        List<User> visible = adminService.filterUsers(roleFilterComboBox.getValue(), userSearchField.getText());
        users.setAll(visible);
        usersTable.refresh();

        long locked = all.stream().filter(User::isLocked).count();
        long active = all.size() - locked;
        userCountLabel.setText(visible.size() + " shown • " + all.size() + " total • " + locked + " locked");
        summaryChip.setText(all.size() + " users • " + active + " active • " + locked + " locked");

        if (selectedUserId != null) {
            for (int i = 0; i < users.size(); i++) {
                if (users.get(i).getUserId().equals(selectedUserId)) {
                    usersTable.getSelectionModel().select(i);
                    break;
                }
            }
        }
        updateUserButtons();
    }

    private void updateUserButtons() {
        User selected = usersTable.getSelectionModel().getSelectedItem();
        boolean manageable = adminService.canManageUser(admin, selected);
        lockUserButton.setDisable(!manageable);
        deleteUserButton.setDisable(!manageable);
        lockUserButton.setText(selected != null && selected.isLocked() ? "Unlock Account" : "Lock Account");
        if (selected == null) {
            userHintLabel.setText("Select an account to lock, unlock or delete it.");
        } else if (!manageable) {
            userHintLabel.setText("Administrator accounts cannot be locked or deleted here.");
        } else {
            userHintLabel.setText(selected.getUserName() + " is " + (selected.isLocked() ? "locked" : "active") + ".");
        }
    }

    @FXML
    private void handleToggleLock() {
        User selected = usersTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            AlertHelper.showWarning("No User Selected", "Please select a user account.");
            return;
        }
        boolean lock = !selected.isLocked();
        if (lock && !AlertHelper.showConfirmation("Lock Account",
                "Lock \"" + selected.getUserName() + "\"? They will not be able to sign in until unlocked.")) {
            return;
        }
        try {
            adminService.setUserLocked(admin, selected, lock);
        } catch (InvalidOperationException e) {
            AlertHelper.showError("Cannot Change Account", e.getMessage());
        }
        refreshUsers();
    }

    @FXML
    private void handleDeleteUser() {
        User selected = usersTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            AlertHelper.showWarning("No User Selected", "Please select a user account.");
            return;
        }
        if (!AlertHelper.showConfirmation("Delete Account",
                "Permanently delete \"" + selected.getUserName() + "\"? This cannot be undone.")) {
            return;
        }
        try {
            adminService.deleteUser(admin, selected);
        } catch (InvalidOperationException e) {
            AlertHelper.showError("Cannot Delete Account", e.getMessage());
        }
        refreshUsers();
    }

    @FXML
    private void handleRefresh() {
        DataStore.getInstance().reloadFromDatabase();
        refreshUsers();
    }

    @FXML
    private void handleLogout() {
        AppSession.getInstance().logout();
        SceneManager.switchScene(SceneManager.AUTH_VIEW, MainApp.APP_TITLE + " - Sign In");
    }
}
