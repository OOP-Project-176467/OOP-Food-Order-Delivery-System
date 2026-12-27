package com.fooddelivery.controller;

import com.fooddelivery.MainApp;
import com.fooddelivery.exception.InvalidOperationException;
import com.fooddelivery.model.order.Order;
import com.fooddelivery.model.payment.PaymentStatus;
import com.fooddelivery.model.user.Driver;
import com.fooddelivery.model.user.User;
import com.fooddelivery.service.AppSession;
import com.fooddelivery.service.DataStore;
import com.fooddelivery.service.OrderService;
import com.fooddelivery.util.AlertHelper;
import com.fooddelivery.util.FormatUtil;
import com.fooddelivery.util.SceneManager;
import com.fooddelivery.util.StatusBadge;
import com.fooddelivery.util.ViewRefresher;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.ToggleButton;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.VBox;

import java.util.List;
import java.util.stream.Collectors;

/**
 * Controller for DriverView.fxml: availability toggle, picking up up to 5 concurrent orders,
 * and completing deliveries individually.
 */
public class DriverController {
    @FXML private BorderPane rootPane;
    @FXML private Label welcomeLabel;
    @FXML private ToggleButton availabilityToggle;

    @FXML private Label waitingCountLabel;
    @FXML private Button acceptButton;
    @FXML private TableView<Order> waitingTable;
    @FXML private TableColumn<Order, String> waitingIdColumn;
    @FXML private TableColumn<Order, String> waitingPickupColumn;
    @FXML private TableColumn<Order, String> waitingDropoffColumn;
    @FXML private TableColumn<Order, String> waitingTotalColumn;

    @FXML private TableView<Order> historyTable;
    @FXML private TableColumn<Order, String> historyIdColumn;
    @FXML private TableColumn<Order, String> historyRestaurantColumn;
    @FXML private TableColumn<Order, String> historyCustomerColumn;
    @FXML private TableColumn<Order, String> historyStatusColumn;

    @FXML private Label activeDeliveryCountLabel;
    @FXML private Label noDeliveryLabel;
    @FXML private ListView<Order> activeDeliveriesList;
    @FXML private VBox deliveryBox;
    @FXML private Label deliveryOrderIdLabel;
    @FXML private Label deliveryStatusLabel;
    @FXML private Label deliveryPickupLabel;
    @FXML private Label deliveryCustomerLabel;
    @FXML private Label deliveryAddressLabel;
    @FXML private Label deliveryCollectLabel;
    @FXML private ListView<String> deliveryItemsList;
    @FXML private Button completeButton;

    private final OrderService orderService = new OrderService();
    private final ObservableList<Order> waitingOrders = FXCollections.observableArrayList();
    private final ObservableList<Order> activeDeliveries = FXCollections.observableArrayList();
    private final ObservableList<Order> historyOrders = FXCollections.observableArrayList();
    private Driver driver;

    @FXML
    public void initialize() {
        User user = AppSession.getInstance().getCurrentUser();
        if (!(user instanceof Driver)) {
            AppSession.getInstance().logout();
            SceneManager.switchScene(SceneManager.AUTH_VIEW, MainApp.APP_TITLE + " - Sign In");
            return;
        }
        driver = (Driver) user;
        welcomeLabel.setText("Driver " + driver.getUserName() + " • " + driver.getVehicleNumber());

        setupTables();
        waitingTable.setItems(waitingOrders);
        historyTable.setItems(historyOrders);
        waitingTable.getSelectionModel().selectedItemProperty().addListener((obs, oldOrder, newOrder) -> updateButtons());

        activeDeliveriesList.setItems(activeDeliveries);
        activeDeliveriesList.setCellFactory(list -> new ActiveDeliveryCell());
        activeDeliveriesList.getSelectionModel().selectedItemProperty()
                .addListener((obs, oldOrder, newOrder) -> showSelectedDelivery(newOrder));

        refresh();
        ViewRefresher.attach(rootPane, () -> {
            if (DataStore.getInstance().syncFromDatabase()) {
                refresh();
            }
        });
    }

    private void setupTables() {
        waitingTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        waitingIdColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getOrderId()));
        waitingPickupColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(
                c.getValue().getRestaurant().getName() + " — " + c.getValue().getRestaurant().getAddress()));
        waitingDropoffColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getDeliveryAddress()));
        waitingTotalColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(
                FormatUtil.formatCurrency(c.getValue().getTotalAmount())));

        historyTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        historyIdColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getOrderId()));
        historyRestaurantColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getRestaurant().getName()));
        historyCustomerColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getCustomer().getUserName()));
        historyStatusColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getStatus().name()));
        historyStatusColumn.setCellFactory(column -> new StatusBadge.Cell<>());
    }

    /** Reloads all lists from OrderService; also called every few seconds by the auto-refresh timer. */
    private void refresh() {
        DataStore.getInstance().findUserById(driver.getUserId())
                .filter(Driver.class::isInstance)
                .map(Driver.class::cast)
                .ifPresent(freshDriver -> {
                    driver = freshDriver;
                    AppSession.getInstance().refreshCurrentUser(freshDriver);
                });

        Order selectedWaiting = waitingTable.getSelectionModel().getSelectedItem();
        String selectedWaitingId = selectedWaiting == null ? null : selectedWaiting.getOrderId();
        waitingOrders.setAll(orderService.getWaitingOrdersForDriver());
        if (selectedWaitingId != null) {
            for (int i = 0; i < waitingOrders.size(); i++) {
                if (waitingOrders.get(i).getOrderId().equals(selectedWaitingId)) {
                    waitingTable.getSelectionModel().select(i);
                    break;
                }
            }
        }
        waitingCountLabel.setText(waitingOrders.size() + " order(s) waiting");

        List<Order> history = orderService.getDriverHistory(driver);
        historyOrders.setAll(history);
        historyTable.refresh();

        Order selectedActive = activeDeliveriesList.getSelectionModel().getSelectedItem();
        String selectedActiveId = selectedActive == null ? null : selectedActive.getOrderId();
        List<Order> current = orderService.getCurrentDeliveries(driver);
        activeDeliveries.setAll(current);
        activeDeliveriesList.refresh();

        boolean hasActive = !activeDeliveries.isEmpty();
        activeDeliveryCountLabel.setText(activeDeliveries.size() + " / " + OrderService.MAX_ACTIVE_DELIVERIES + " active");
        noDeliveryLabel.setVisible(!hasActive);
        noDeliveryLabel.setManaged(!hasActive);
        activeDeliveriesList.setVisible(hasActive);
        activeDeliveriesList.setManaged(hasActive);

        if (hasActive) {
            Order freshActive = null;
            if (selectedActiveId != null) {
                for (int i = 0; i < activeDeliveries.size(); i++) {
                    if (activeDeliveries.get(i).getOrderId().equals(selectedActiveId)) {
                        freshActive = activeDeliveries.get(i);
                        activeDeliveriesList.getSelectionModel().select(i);
                        break;
                    }
                }
            }
            if (freshActive == null) {
                activeDeliveriesList.getSelectionModel().selectFirst();
                freshActive = activeDeliveries.get(0);
            }
            showSelectedDelivery(freshActive);
        } else {
            showSelectedDelivery(null);
        }

        updateAvailabilityToggle();
        updateButtons();
    }

    private void showSelectedDelivery(Order order) {
        boolean delivering = order != null;
        deliveryBox.setVisible(delivering);
        deliveryBox.setManaged(delivering);
        if (!delivering) {
            return;
        }
        deliveryOrderIdLabel.setText(order.getOrderId());
        StatusBadge.apply(deliveryStatusLabel, order.getStatus());
        deliveryPickupLabel.setText(order.getRestaurant().getName() + "\n" + order.getRestaurant().getAddress());
        deliveryCustomerLabel.setText(order.getCustomer().getUserName() + " • " + order.getCustomer().getPhone());
        deliveryAddressLabel.setText(order.getDeliveryAddress());
        boolean paid = order.getPayment() != null
                && order.getPayment().getStatus() == PaymentStatus.COMPLETED;
        deliveryCollectLabel.setText(paid
                ? "Already paid online"
                : FormatUtil.formatCurrency(order.getTotalAmount()) + " (cash)");
        deliveryItemsList.getItems().setAll(order.getItems().stream()
                .map(item -> item.getQuantity() + " × " + item.getMenuItem().getName())
                .collect(Collectors.toList()));
    }

    private void updateAvailabilityToggle() {
        int activeCount = activeDeliveries.size();
        boolean full = activeCount >= OrderService.MAX_ACTIVE_DELIVERIES;
        availabilityToggle.setSelected(driver.isAvailable());
        if (full) {
            availabilityToggle.setText("Full (" + activeCount + "/" + OrderService.MAX_ACTIVE_DELIVERIES + ")");
        } else {
            String suffix = activeCount > 0 ? " (" + activeCount + "/" + OrderService.MAX_ACTIVE_DELIVERIES + ")" : "";
            availabilityToggle.setText((driver.isAvailable() ? "Available" : "Offline") + suffix);
        }
    }

    private void updateButtons() {
        boolean full = activeDeliveries.size() >= OrderService.MAX_ACTIVE_DELIVERIES;
        acceptButton.setDisable(full || waitingTable.getSelectionModel().getSelectedItem() == null);
        availabilityToggle.setDisable(full);
    }

    @FXML
    private void handleToggleAvailability() {
        boolean wantAvailable = availabilityToggle.isSelected();
        try {
            orderService.setDriverAvailability(driver, wantAvailable);
        } catch (InvalidOperationException e) {
            AlertHelper.showWarning("Cannot Change Status", e.getMessage());
        }
        refresh();
    }

    @FXML
    private void handleAcceptOrder() {
        Order order = waitingTable.getSelectionModel().getSelectedItem();
        if (order == null) {
            AlertHelper.showWarning("No Order Selected", "Please select an order to deliver.");
            return;
        }
        if (activeDeliveries.size() >= OrderService.MAX_ACTIVE_DELIVERIES) {
            AlertHelper.showWarning("Delivery Limit Reached",
                    "You can deliver at most " + OrderService.MAX_ACTIVE_DELIVERIES + " orders at the same time.");
            refresh();
            return;
        }
        if (!driver.isAvailable()) {
            boolean goOnline = AlertHelper.showConfirmation("You Are Offline",
                    "You must be available to accept orders. Go online and accept " + order.getOrderId() + "?");
            if (!goOnline) {
                return;
            }
            try {
                orderService.setDriverAvailability(driver, true);
            } catch (InvalidOperationException e) {
                AlertHelper.showError("Cannot Go Online", e.getMessage());
                refresh();
                return;
            }
        }
        try {
            orderService.deliverOrder(driver, order);
            AlertHelper.showSuccess("Order Accepted", "Pick up " + order.getOrderId() + " at "
                    + order.getRestaurant().getName() + " and deliver it to " + order.getDeliveryAddress() + ".");
        } catch (InvalidOperationException e) {
            AlertHelper.showError("Cannot Accept Order", e.getMessage());
        }
        refresh();
        if (activeDeliveries.contains(order)) {
            activeDeliveriesList.getSelectionModel().select(order);
        }
    }

    @FXML
    private void handleCompleteDelivery() {
        Order order = activeDeliveriesList.getSelectionModel().getSelectedItem();
        if (order == null) {
            AlertHelper.showWarning("No Delivery Selected", "Please select an active delivery to complete.");
            refresh();
            return;
        }
        if (!AlertHelper.showConfirmation("Confirm Delivery",
                "Confirm that " + order.getOrderId() + " has been handed to " + order.getCustomer().getUserName() + "?")) {
            return;
        }
        try {
            orderService.completeDelivery(driver, order);
            AlertHelper.showSuccess("Delivery Completed", order.getOrderId() + " has been delivered.");
        } catch (InvalidOperationException e) {
            AlertHelper.showError("Cannot Complete Delivery", e.getMessage());
        }
        refresh();
    }

    @FXML
    private void handleRefresh() {
        DataStore.getInstance().reloadFromDatabase();
        refresh();
    }

    @FXML
    private void handleLogout() {
        AppSession.getInstance().logout();
        SceneManager.switchScene(SceneManager.AUTH_VIEW, MainApp.APP_TITLE + " - Sign In");
    }

    private static class ActiveDeliveryCell extends ListCell<Order> {
        @Override
        protected void updateItem(Order item, boolean empty) {
            super.updateItem(item, empty);
            if (empty || item == null) {
                setText(null);
            } else {
                setText(item.getOrderId() + " • " + item.getRestaurant().getName() + " → " + item.getDeliveryAddress());
            }
        }
    }
}
