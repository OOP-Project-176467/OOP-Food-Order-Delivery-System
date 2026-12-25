package com.fooddelivery.controller;

import com.fooddelivery.MainApp;
import com.fooddelivery.exception.InvalidOperationException;
import com.fooddelivery.model.order.Order;
import com.fooddelivery.model.payment.Payment;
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
import javafx.scene.control.ListView;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.ToggleButton;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.VBox;

import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Controller for DriverView.fxml: availability toggle, picking up ready orders and completing deliveries.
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

    @FXML private Label noDeliveryLabel;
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

        refresh();
        ViewRefresher.attach(rootPane, this::refresh);
    }

    private void setupTables() {
        waitingTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        waitingIdColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getOrderId()));
        waitingPickupColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(
                c.getValue().getRestaurant().getName() + " — " + c.getValue().getRestaurant().getAddress()));
        waitingDropoffColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getDeliveryAddress()));
        waitingTotalColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(
                FormatUtil.formatCurrency(c.getValue().getTotalAmount())));

        historyTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        historyIdColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getOrderId()));
        historyRestaurantColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getRestaurant().getName()));
        historyCustomerColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getCustomer().getUserName()));
        historyStatusColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getStatus()));
        historyStatusColumn.setCellFactory(column -> new StatusBadge.Cell<>());
    }

    /** Reloads all lists from the DataStore; also called every few seconds by the auto-refresh timer. */
    private void refresh() {
        Order selected = waitingTable.getSelectionModel().getSelectedItem();
        waitingOrders.setAll(DataStore.getInstance().findOrdersWaitingForDriver());
        if (selected != null && waitingOrders.contains(selected)) {
            waitingTable.getSelectionModel().select(selected);
        }
        waitingCountLabel.setText(waitingOrders.size() + " order(s) waiting");

        List<Order> history = DataStore.getInstance().findOrdersByDriver(driver).stream()
                .sorted(Comparator.comparing(Order::getOrderDate).reversed())
                .collect(Collectors.toList());
        historyOrders.setAll(history);
        historyTable.refresh();

        showCurrentDelivery(orderService.getCurrentDelivery(driver));
        updateAvailabilityToggle();
        updateButtons();
    }

    private void showCurrentDelivery(Order order) {
        boolean delivering = order != null;
        noDeliveryLabel.setVisible(!delivering);
        noDeliveryLabel.setManaged(!delivering);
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
                && Payment.STATUS_COMPLETED.equals(order.getPayment().getStatus());
        deliveryCollectLabel.setText(paid
                ? "Already paid online"
                : FormatUtil.formatCurrency(order.getTotalAmount()) + " (cash)");
        deliveryItemsList.getItems().setAll(order.getItems().stream()
                .map(item -> item.getQuantity() + " × " + item.getMenuItem().getName())
                .collect(Collectors.toList()));
    }

    private void updateAvailabilityToggle() {
        boolean busy = orderService.getCurrentDelivery(driver) != null;
        availabilityToggle.setSelected(driver.getAvailable());
        availabilityToggle.setText(busy ? "Busy — delivering" : (driver.getAvailable() ? "Available" : "Offline"));
    }

    private void updateButtons() {
        boolean busy = orderService.getCurrentDelivery(driver) != null;
        acceptButton.setDisable(busy || waitingTable.getSelectionModel().getSelectedItem() == null);
        availabilityToggle.setDisable(busy);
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
        if (!driver.getAvailable()) {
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
    }

    @FXML
    private void handleCompleteDelivery() {
        Order order = orderService.getCurrentDelivery(driver);
        if (order == null) {
            AlertHelper.showWarning("No Delivery", "You are not delivering any order.");
            refresh();
            return;
        }
        if (!AlertHelper.showConfirmation("Confirm Delivery",
                "Confirm that " + order.getOrderId() + " has been handed to " + order.getCustomer().getUserName() + "?")) {
            return;
        }
        try {
            orderService.completeDelivery(driver, order);
            AlertHelper.showSuccess("Delivery Completed", order.getOrderId() + " has been delivered. You are available again.");
        } catch (InvalidOperationException e) {
            AlertHelper.showError("Cannot Complete Delivery", e.getMessage());
        }
        refresh();
    }

    @FXML
    private void handleRefresh() {
        refresh();
    }

    @FXML
    private void handleLogout() {
        AppSession.getInstance().logout();
        SceneManager.switchScene(SceneManager.AUTH_VIEW, MainApp.APP_TITLE + " - Sign In");
    }
}
