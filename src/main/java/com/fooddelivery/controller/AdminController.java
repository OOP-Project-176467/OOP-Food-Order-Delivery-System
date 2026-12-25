package com.fooddelivery.controller;

import com.fooddelivery.MainApp;
import com.fooddelivery.exception.InvalidInputException;
import com.fooddelivery.exception.InvalidOperationException;
import com.fooddelivery.model.restaurant.Restaurant;
import com.fooddelivery.model.user.Admin;
import com.fooddelivery.model.user.Customer;
import com.fooddelivery.model.user.Driver;
import com.fooddelivery.model.user.RestaurantStaff;
import com.fooddelivery.model.user.User;
import com.fooddelivery.service.AdminService;
import com.fooddelivery.service.AppSession;
import com.fooddelivery.service.DataStore;
import com.fooddelivery.util.AlertHelper;
import com.fooddelivery.util.SceneManager;
import com.fooddelivery.util.StatusBadge;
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

import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

/**
 * Controller for AdminView.fxml: managing user accounts (lock/unlock/delete) and restaurants (add/delete).
 */
public class AdminController {
    static final String ROLE_ALL = "All roles";
    static final String ROLE_CUSTOMER = "Customers";
    static final String ROLE_STAFF = "Restaurant staff";
    static final String ROLE_DRIVER = "Drivers";
    static final String ROLE_ADMIN = "Admins";
    static final String STATUS_ACTIVE = "ACTIVE";
    static final String STATUS_LOCKED = "LOCKED";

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

    @FXML private Label restaurantCountLabel;
    @FXML private TableView<Restaurant> restaurantsTable;
    @FXML private TableColumn<Restaurant, String> restaurantIdColumn;
    @FXML private TableColumn<Restaurant, String> restaurantNameColumn;
    @FXML private TableColumn<Restaurant, String> restaurantAddressColumn;
    @FXML private TableColumn<Restaurant, String> restaurantRatingColumn;
    @FXML private TableColumn<Restaurant, String> restaurantItemsColumn;
    @FXML private TableColumn<Restaurant, String> restaurantOrdersColumn;
    @FXML private Button deleteRestaurantButton;
    @FXML private TextField restaurantNameField;
    @FXML private TextField restaurantAddressField;

    private final AdminService adminService = new AdminService();
    private final ObservableList<User> users = FXCollections.observableArrayList();
    private final ObservableList<Restaurant> restaurants = FXCollections.observableArrayList();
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

        setupUsersTab();
        setupRestaurantsTab();
        refreshAll();
    }

    // ------------------------------------------------------------------ users

    private void setupUsersTab() {
        roleFilterComboBox.getItems().setAll(ROLE_ALL, ROLE_CUSTOMER, ROLE_STAFF, ROLE_DRIVER, ROLE_ADMIN);
        roleFilterComboBox.setValue(ROLE_ALL);
        roleFilterComboBox.valueProperty().addListener((obs, oldValue, newValue) -> refreshUsers());
        userSearchField.textProperty().addListener((obs, oldValue, newValue) -> refreshUsers());

        usersTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        userIdColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getUserId()));
        usernameColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getUserName()
                + (c.getValue() == admin ? " (you)" : "")));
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
        User selected = usersTable.getSelectionModel().getSelectedItem();
        List<User> all = DataStore.getInstance().getUsers();
        List<User> visible = all.stream()
                .filter(u -> matchesRole(u, roleFilterComboBox.getValue()))
                .filter(u -> matchesSearch(u, userSearchField.getText()))
                .collect(Collectors.toList());
        users.setAll(visible);
        usersTable.refresh();
        long locked = all.stream().filter(User::isLocked).count();
        userCountLabel.setText(visible.size() + " shown • " + all.size() + " total • " + locked + " locked");
        if (selected != null && users.contains(selected)) {
            usersTable.getSelectionModel().select(selected);
        }
        updateUserButtons();
    }

    static boolean matchesRole(User user, String roleFilter) {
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

    static boolean matchesSearch(User user, String keyword) {
        if (keyword == null || keyword.isBlank()) {
            return true;
        }
        String key = keyword.trim().toLowerCase(Locale.ROOT);
        return user.getUserName().toLowerCase(Locale.ROOT).contains(key)
                || (user.getEmail() != null && user.getEmail().toLowerCase(Locale.ROOT).contains(key));
    }

    private void updateUserButtons() {
        User selected = usersTable.getSelectionModel().getSelectedItem();
        boolean manageable = selected != null && selected != admin && !(selected instanceof Admin);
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
        refreshAll();
    }

    // ------------------------------------------------------------------ restaurants

    private void setupRestaurantsTab() {
        restaurantsTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        restaurantIdColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getRestaurantId()));
        restaurantNameColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getName()));
        restaurantAddressColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getAddress()));
        restaurantRatingColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(
                String.format(Locale.US, "★ %.1f", c.getValue().getRating())));
        restaurantItemsColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(
                String.valueOf(c.getValue().getMenu().getItems().size())));
        restaurantOrdersColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(
                String.valueOf(DataStore.getInstance().findOrdersByRestaurant(c.getValue()).size())));

        restaurantsTable.setItems(restaurants);
        restaurantsTable.getSelectionModel().selectedItemProperty().addListener((obs, oldValue, newValue) ->
                deleteRestaurantButton.setDisable(newValue == null));
    }

    private void refreshRestaurants() {
        Restaurant selected = restaurantsTable.getSelectionModel().getSelectedItem();
        restaurants.setAll(DataStore.getInstance().getRestaurants());
        restaurantsTable.refresh();
        restaurantCountLabel.setText(restaurants.size() + " restaurant(s)");
        if (selected != null && restaurants.contains(selected)) {
            restaurantsTable.getSelectionModel().select(selected);
        }
        deleteRestaurantButton.setDisable(restaurantsTable.getSelectionModel().getSelectedItem() == null);
    }

    @FXML
    private void handleAddRestaurant() {
        try {
            Restaurant restaurant = adminService.addRestaurant(restaurantNameField.getText(), restaurantAddressField.getText());
            restaurantNameField.clear();
            restaurantAddressField.clear();
            refreshAll();
            restaurantsTable.getSelectionModel().select(restaurant);
            AlertHelper.showSuccess("Restaurant Added", "\"" + restaurant.getName() + "\" (" + restaurant.getRestaurantId()
                    + ") has been added. Its staff can now manage the menu.");
        } catch (InvalidInputException e) {
            AlertHelper.showWarning("Invalid Restaurant", e.getMessage());
        }
    }

    @FXML
    private void handleDeleteRestaurant() {
        Restaurant selected = restaurantsTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            AlertHelper.showWarning("No Restaurant Selected", "Please select a restaurant.");
            return;
        }
        if (!AlertHelper.showConfirmation("Delete Restaurant",
                "Delete \"" + selected.getName() + "\" and its menu? Staff linked to it will be unlinked.")) {
            return;
        }
        try {
            adminService.deleteRestaurant(selected);
        } catch (InvalidOperationException e) {
            AlertHelper.showError("Cannot Delete Restaurant", e.getMessage());
        }
        refreshAll();
    }

    // ------------------------------------------------------------------ navigation

    private void refreshAll() {
        refreshUsers();
        refreshRestaurants();
        summaryChip.setText(DataStore.getInstance().getUsers().size() + " users • "
                + DataStore.getInstance().getRestaurants().size() + " restaurants");
    }

    @FXML
    private void handleRefresh() {
        refreshAll();
    }

    @FXML
    private void handleLogout() {
        AppSession.getInstance().logout();
        SceneManager.switchScene(SceneManager.AUTH_VIEW, MainApp.APP_TITLE + " - Sign In");
    }
}
