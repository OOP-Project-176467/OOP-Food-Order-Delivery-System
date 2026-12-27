package com.fooddelivery.controller;

import com.fooddelivery.MainApp;
import com.fooddelivery.exception.InvalidInputException;
import com.fooddelivery.exception.InvalidOperationException;
import com.fooddelivery.exception.UserAlreadyExistsException;
import com.fooddelivery.model.restaurant.Restaurant;
import com.fooddelivery.model.user.Manager;
import com.fooddelivery.model.user.RestaurantStaff;
import com.fooddelivery.model.user.User;
import com.fooddelivery.service.AppSession;
import com.fooddelivery.service.DataStore;
import com.fooddelivery.service.MenuService;
import com.fooddelivery.service.StaffManagementService;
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
import javafx.scene.control.ListCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;

import java.util.List;

/**
 * Controller for StaffManagementView.fxml: allows a Restaurant Manager to automatically provision
 * and manage Staff (staff_&lt;id&gt;) and Chef (chef_&lt;id&gt;) accounts using the shared User ID
 * sequence and default password 123456, for any restaurant they manage.
 */
public class StaffManagementController {
    static final String STATUS_ACTIVE = "ACTIVE";
    static final String STATUS_LOCKED = "LOCKED";

    @FXML private BorderPane rootPane;
    @FXML private Label welcomeLabel;
    @FXML private ComboBox<Restaurant> restaurantComboBox;

    @FXML private Label teamCountLabel;
    @FXML private ComboBox<String> roleFilterComboBox;
    @FXML private TableView<RestaurantStaff> teamTable;
    @FXML private TableColumn<RestaurantStaff, String> staffIdColumn;
    @FXML private TableColumn<RestaurantStaff, String> usernameColumn;
    @FXML private TableColumn<RestaurantStaff, String> roleColumn;
    @FXML private TableColumn<RestaurantStaff, String> emailColumn;
    @FXML private TableColumn<RestaurantStaff, String> phoneColumn;
    @FXML private TableColumn<RestaurantStaff, String> statusColumn;
    @FXML private Label accountHintLabel;
    @FXML private Button lockAccountButton;
    @FXML private Button resetPasswordButton;
    @FXML private Button deleteAccountButton;

    @FXML private Button quickAddStaffButton;
    @FXML private Button quickAddChefButton;
    @FXML private ComboBox<String> accountTypeComboBox;
    @FXML private Label previewUsernameLabel;
    @FXML private Label previewPasswordLabel;
    @FXML private Label previewRestaurantLabel;
    @FXML private TextField emailField;
    @FXML private TextField phoneField;
    @FXML private Button createAccountButton;

    private final StaffManagementService staffManagementService = new StaffManagementService();
    private final MenuService menuService = new MenuService();
    private final ObservableList<RestaurantStaff> teamMembers = FXCollections.observableArrayList();

    private Manager manager;
    private Restaurant restaurant;
    private boolean updatingRestaurantPicker = false;

    @FXML
    public void initialize() {
        User user = AppSession.getInstance().getCurrentUser();
        if (!(user instanceof Manager currentManager) || !currentManager.canManageStaff()) {
            AppSession.getInstance().logout();
            SceneManager.switchScene(SceneManager.AUTH_VIEW, MainApp.APP_TITLE + " - Sign In");
            return;
        }
        this.manager = currentManager;
        List<Restaurant> managed = menuService.findRestaurantsOf(this.manager);
        if (managed.isEmpty()) {
            SceneManager.switchScene(SceneManager.STAFF_VIEW, MainApp.APP_TITLE + " - " + this.manager.getRole());
            return;
        }

        Restaurant preferred = AppSession.getInstance().getCurrentRestaurant();
        this.restaurant = (preferred != null && managed.contains(preferred))
                ? managed.get(managed.indexOf(preferred))
                : managed.get(0);
        AppSession.getInstance().setCurrentRestaurant(this.restaurant);

        welcomeLabel.setText(manager.getRole() + " • " + manager.getUserName());
        previewPasswordLabel.setText(StaffManagementService.DEFAULT_STAFF_PASSWORD);

        setupRestaurantPicker(managed);
        setupTable();
        setupProvisionForm();
        refreshAll();
        ViewRefresher.attach(rootPane, this::refreshLiveData);
    }

    private void refreshLiveData() {
        if (DataStore.getInstance().syncFromDatabase()) {
            reloadManagedWorkspace();
        }
    }

    private void reloadManagedWorkspace() {
        DataStore.getInstance().findUserById(this.manager.getUserId())
                .filter(Manager.class::isInstance)
                .map(Manager.class::cast)
                .ifPresent(freshManager -> {
                    this.manager = freshManager;
                    AppSession.getInstance().refreshCurrentUser(freshManager);
                });

        List<Restaurant> managed = menuService.findRestaurantsOf(this.manager);
        if (managed.isEmpty()) {
            SceneManager.switchScene(SceneManager.STAFF_VIEW, MainApp.APP_TITLE + " - " + this.manager.getRole());
            return;
        }
        String currentResId = this.restaurant == null ? null : this.restaurant.getRestaurantId();
        Restaurant matched = managed.get(0);
        if (currentResId != null) {
            for (Restaurant candidate : managed) {
                if (candidate.getRestaurantId().equals(currentResId)) {
                    matched = candidate;
                    break;
                }
            }
        }
        this.restaurant = matched;
        AppSession.getInstance().setCurrentRestaurant(this.restaurant);
        updatingRestaurantPicker = true;
        try {
            restaurantComboBox.getItems().setAll(managed);
            restaurantComboBox.setValue(this.restaurant);
        } finally {
            updatingRestaurantPicker = false;
        }
        refreshAll();
    }

    private void setupRestaurantPicker(List<Restaurant> managed) {
        restaurantComboBox.setCellFactory(list -> new RestaurantCell());
        restaurantComboBox.setButtonCell(new RestaurantCell());
        updatingRestaurantPicker = true;
        try {
            restaurantComboBox.getItems().setAll(managed);
            restaurantComboBox.setValue(this.restaurant);
        } finally {
            updatingRestaurantPicker = false;
        }
        restaurantComboBox.valueProperty().addListener((obs, oldVal, newVal) -> {
            if (updatingRestaurantPicker || newVal == null) {
                return;
            }
            this.restaurant = newVal;
            AppSession.getInstance().setCurrentRestaurant(newVal);
            refreshAll();
        });
    }

    private void setupTable() {
        roleFilterComboBox.getItems().setAll(
                StaffManagementService.FILTER_ALL,
                StaffManagementService.FILTER_STAFF,
                StaffManagementService.FILTER_CHEF
        );
        roleFilterComboBox.setValue(StaffManagementService.FILTER_ALL);
        roleFilterComboBox.valueProperty().addListener((obs, oldVal, newVal) -> refreshTeam());

        teamTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        staffIdColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getUserId()));
        usernameColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getUserName()));
        roleColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getRole()));
        emailColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getEmail()));
        phoneColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getPhone()));
        statusColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(
                c.getValue().isLocked() ? STATUS_LOCKED : STATUS_ACTIVE));
        statusColumn.setCellFactory(column -> new StatusBadge.Cell<>());

        teamTable.setItems(teamMembers);
        teamTable.getSelectionModel().selectedItemProperty()
                .addListener((obs, oldMember, newMember) -> updateActionButtons());
    }

    private void setupProvisionForm() {
        accountTypeComboBox.getItems().setAll(
                StaffManagementService.ACCOUNT_TYPE_STAFF,
                StaffManagementService.ACCOUNT_TYPE_CHEF
        );
        accountTypeComboBox.setValue(StaffManagementService.ACCOUNT_TYPE_STAFF);
        accountTypeComboBox.valueProperty().addListener((obs, oldVal, newVal) -> updateCredentialPreview());
    }

    private void refreshAll() {
        previewRestaurantLabel.setText(restaurant.getName());
        refreshTeam();
        updateCredentialPreview();
    }

    private void refreshTeam() {
        RestaurantStaff selected = teamTable.getSelectionModel().getSelectedItem();
        String selectedUserId = selected == null ? null : selected.getUserId();
        List<RestaurantStaff> all = staffManagementService.getManagedTeam(manager, restaurant, StaffManagementService.FILTER_ALL);
        List<RestaurantStaff> visible = staffManagementService.getManagedTeam(manager, restaurant, roleFilterComboBox.getValue());
        teamMembers.setAll(visible);
        teamTable.refresh();

        long staffCount = all.stream().filter(m -> User.TYPE_STAFF.equals(m.getUserType())).count();
        long chefCount = all.stream().filter(m -> User.TYPE_CHEF.equals(m.getUserType())).count();
        teamCountLabel.setText(visible.size() + " shown • " + staffCount + " staff • " + chefCount + " chef(s)");

        if (selectedUserId != null) {
            for (int i = 0; i < teamMembers.size(); i++) {
                if (teamMembers.get(i).getUserId().equals(selectedUserId)) {
                    teamTable.getSelectionModel().select(i);
                    break;
                }
            }
        }
        updateActionButtons();
    }

    private void updateCredentialPreview() {
        String selectedType = accountTypeComboBox.getValue();
        if (selectedType == null) {
            selectedType = StaffManagementService.ACCOUNT_TYPE_STAFF;
        }
        String nextStaff = staffManagementService.previewNextUsername(StaffManagementService.ACCOUNT_TYPE_STAFF);
        String nextChef = staffManagementService.previewNextUsername(StaffManagementService.ACCOUNT_TYPE_CHEF);
        quickAddStaffButton.setText("+ Add Staff (" + nextStaff + ")");
        quickAddChefButton.setText("+ Add Chef (" + nextChef + ")");
        previewUsernameLabel.setText(staffManagementService.previewNextUsername(selectedType));
    }

    private void updateActionButtons() {
        RestaurantStaff selected = teamTable.getSelectionModel().getSelectedItem();
        boolean manageable = staffManagementService.canManageAccount(manager, selected);
        lockAccountButton.setDisable(!manageable);
        resetPasswordButton.setDisable(!manageable);
        deleteAccountButton.setDisable(!manageable);
        lockAccountButton.setText(selected != null && selected.isLocked() ? "Unlock Account" : "Lock Account");

        if (selected == null) {
            accountHintLabel.setText("Select a Staff or Chef account to lock, reset password, or delete.");
        } else {
            accountHintLabel.setText(selected.getUserName() + " (" + selected.getStaffRole() + ") is "
                    + (selected.isLocked() ? "locked" : "active") + ".");
        }
    }

    @FXML
    private void handleQuickAddStaff() {
        provisionAndNotify(StaffManagementService.ACCOUNT_TYPE_STAFF, "", "");
    }

    @FXML
    private void handleQuickAddChef() {
        provisionAndNotify(StaffManagementService.ACCOUNT_TYPE_CHEF, "", "");
    }

    @FXML
    private void handleCreateAccount() {
        String type = accountTypeComboBox.getValue();
        boolean created = provisionAndNotify(type, emailField.getText(), phoneField.getText());
        if (created) {
            emailField.clear();
            phoneField.clear();
        }
    }

    private boolean provisionAndNotify(String accountType, String email, String phone) {
        try {
            RestaurantStaff created = staffManagementService.provisionAccount(manager, restaurant, accountType, email, phone);
            refreshAll();
            teamTable.getSelectionModel().select(created);
            AlertHelper.showSuccess(
                    "Account Provisioned",
                    "Created " + created.getRole() + " account:\n"
                            + "User ID: " + created.getUserId() + "\n"
                            + "Username: " + created.getUserName() + "\n"
                            + "Default Password: " + StaffManagementService.DEFAULT_STAFF_PASSWORD + "\n"
                            + "Restaurant: " + restaurant.getName()
            );
            return true;
        } catch (InvalidInputException e) {
            AlertHelper.showWarning("Invalid Input", e.getMessage());
            return false;
        } catch (InvalidOperationException | UserAlreadyExistsException e) {
            AlertHelper.showError("Cannot Create Account", e.getMessage());
            return false;
        }
    }

    @FXML
    private void handleToggleLock() {
        RestaurantStaff selected = teamTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            AlertHelper.showWarning("No Account Selected", "Please select a Staff or Chef account first.");
            return;
        }
        boolean lock = !selected.isLocked();
        if (lock && !AlertHelper.showConfirmation("Lock Account",
                "Lock \"" + selected.getUserName() + "\"? They will not be able to sign in until unlocked.")) {
            return;
        }
        try {
            staffManagementService.setAccountLocked(manager, selected, lock);
        } catch (InvalidOperationException e) {
            AlertHelper.showError("Cannot Update Account", e.getMessage());
        }
        refreshTeam();
    }

    @FXML
    private void handleResetPassword() {
        RestaurantStaff selected = teamTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            AlertHelper.showWarning("No Account Selected", "Please select a Staff or Chef account first.");
            return;
        }
        if (!AlertHelper.showConfirmation("Reset Password",
                "Reset password for \"" + selected.getUserName() + "\" back to \""
                        + StaffManagementService.DEFAULT_STAFF_PASSWORD + "\"?")) {
            return;
        }
        try {
            staffManagementService.resetPasswordToDefault(manager, selected);
            AlertHelper.showSuccess("Password Reset",
                    "Password for \"" + selected.getUserName() + "\" has been reset to \""
                            + StaffManagementService.DEFAULT_STAFF_PASSWORD + "\".");
        } catch (InvalidOperationException e) {
            AlertHelper.showError("Cannot Reset Password", e.getMessage());
        }
    }

    @FXML
    private void handleDeleteAccount() {
        RestaurantStaff selected = teamTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            AlertHelper.showWarning("No Account Selected", "Please select a Staff or Chef account first.");
            return;
        }
        if (!AlertHelper.showConfirmation("Delete Account",
                "Permanently delete \"" + selected.getUserName() + "\"? This cannot be undone.")) {
            return;
        }
        try {
            staffManagementService.deleteAccount(manager, selected);
        } catch (InvalidOperationException e) {
            AlertHelper.showError("Cannot Delete Account", e.getMessage());
        }
        refreshAll();
    }

    @FXML
    private void handleBackToDashboard() {
        AppSession.getInstance().setCurrentRestaurant(restaurant);
        SceneManager.switchScene(SceneManager.STAFF_VIEW, MainApp.APP_TITLE + " - " + manager.getRole());
    }

    @FXML
    private void handleRefresh() {
        DataStore.getInstance().reloadFromDatabase();
        reloadManagedWorkspace();
    }

    @FXML
    private void handleLogout() {
        AppSession.getInstance().logout();
        SceneManager.switchScene(SceneManager.AUTH_VIEW, MainApp.APP_TITLE + " - Sign In");
    }

    private static class RestaurantCell extends ListCell<Restaurant> {
        @Override
        protected void updateItem(Restaurant item, boolean empty) {
            super.updateItem(item, empty);
            setText(empty || item == null ? null : item.getName() + " — " + item.getAddress());
        }
    }
}
