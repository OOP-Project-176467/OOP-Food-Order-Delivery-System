package com.fooddelivery.controller;

import com.fooddelivery.MainApp;
import com.fooddelivery.exception.InvalidInputException;
import com.fooddelivery.exception.InvalidOperationException;
import com.fooddelivery.exception.ItemNotFoundException;
import com.fooddelivery.model.order.Order;
import com.fooddelivery.model.payment.Payment;
import com.fooddelivery.model.restaurant.MenuItem;
import com.fooddelivery.model.restaurant.Restaurant;
import com.fooddelivery.model.user.RestaurantStaff;
import com.fooddelivery.model.user.User;
import com.fooddelivery.service.AppSession;
import com.fooddelivery.service.DataStore;
import com.fooddelivery.service.MenuService;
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
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.TabPane;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.VBox;

import java.text.DecimalFormat;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Controller for StaffView.fxml: restaurant staff process incoming orders and manage their restaurant's menu.
 */
public class StaffController {
    static final String FILTER_ACTIVE = "In progress";
    static final String FILTER_ALL = "All orders";
    static final String FILTER_NEW = "New";
    static final String FILTER_PREPARING = "Preparing";
    static final String FILTER_DONE = "Completed / cancelled";
    static final String STATUS_AVAILABLE = "AVAILABLE";
    static final String STATUS_SOLD_OUT = "SOLD_OUT";

    @FXML private BorderPane rootPane;
    @FXML private Label welcomeLabel;
    @FXML private Label restaurantChip;
    @FXML private VBox assignBox;
    @FXML private ComboBox<Restaurant> restaurantComboBox;
    @FXML private TabPane mainTabPane;

    @FXML private Label orderCountLabel;
    @FXML private ComboBox<String> orderFilterComboBox;
    @FXML private TableView<Order> ordersTable;
    @FXML private TableColumn<Order, String> orderIdColumn;
    @FXML private TableColumn<Order, String> orderTimeColumn;
    @FXML private TableColumn<Order, String> orderCustomerColumn;
    @FXML private TableColumn<Order, String> orderTotalColumn;
    @FXML private TableColumn<Order, String> orderStatusColumn;
    @FXML private Label noOrderSelectedLabel;
    @FXML private VBox orderDetailsBox;
    @FXML private Label detailOrderIdLabel;
    @FXML private Label detailStatusLabel;
    @FXML private Label detailCustomerLabel;
    @FXML private Label detailAddressLabel;
    @FXML private Label detailPaymentLabel;
    @FXML private Label detailDriverLabel;
    @FXML private ListView<String> detailItemsList;
    @FXML private Label detailTotalLabel;
    @FXML private Button acceptOrderButton;
    @FXML private Button readyOrderButton;
    @FXML private Button rejectOrderButton;

    @FXML private Label menuCountLabel;
    @FXML private TableView<MenuItem> menuTable;
    @FXML private TableColumn<MenuItem, String> itemIdColumn;
    @FXML private TableColumn<MenuItem, String> itemNameColumn;
    @FXML private TableColumn<MenuItem, String> itemDescriptionColumn;
    @FXML private TableColumn<MenuItem, String> itemPriceColumn;
    @FXML private TableColumn<MenuItem, String> itemAvailableColumn;
    @FXML private Label formTitleLabel;
    @FXML private TextField itemNameField;
    @FXML private TextArea itemDescriptionArea;
    @FXML private TextField itemPriceField;
    @FXML private CheckBox itemAvailableCheckBox;
    @FXML private Button addItemButton;
    @FXML private Button saveItemButton;
    @FXML private Button deleteItemButton;

    private final OrderService orderService = new OrderService();
    private final MenuService menuService = new MenuService();
    private final ObservableList<Order> orders = FXCollections.observableArrayList();
    private final ObservableList<MenuItem> menuItems = FXCollections.observableArrayList();
    private RestaurantStaff staff;
    private Restaurant restaurant;

    @FXML
    public void initialize() {
        User user = AppSession.getInstance().getCurrentUser();
        if (!(user instanceof RestaurantStaff)) {
            AppSession.getInstance().logout();
            SceneManager.switchScene(SceneManager.AUTH_VIEW, MainApp.APP_TITLE + " - Sign In");
            return;
        }
        staff = (RestaurantStaff) user;
        welcomeLabel.setText(staff.getRole() + " • " + staff.getUserName());

        setupOrdersTab();
        setupMenuTab();
        setupRestaurantPicker();

        loadRestaurant();
        ViewRefresher.attach(rootPane, this::refreshOrders);
    }

    // ------------------------------------------------------------------ restaurant assignment

    private void setupRestaurantPicker() {
        restaurantComboBox.setCellFactory(list -> new RestaurantCell());
        restaurantComboBox.setButtonCell(new RestaurantCell());
    }

    private void loadRestaurant() {
        restaurant = menuService.findRestaurantOf(staff);
        boolean assigned = restaurant != null;
        assignBox.setVisible(!assigned);
        assignBox.setManaged(!assigned);
        mainTabPane.setVisible(assigned);
        mainTabPane.setManaged(assigned);
        restaurantChip.setVisible(assigned);
        if (!assigned) {
            restaurantComboBox.getItems().setAll(DataStore.getInstance().getRestaurants());
            return;
        }
        restaurantChip.setText(restaurant.getName());
        refreshOrders();
        refreshMenu();
    }

    @FXML
    private void handleAssignRestaurant() {
        Restaurant selected = restaurantComboBox.getValue();
        if (selected == null) {
            AlertHelper.showWarning("No Restaurant Selected", "Please choose the restaurant you work at.");
            return;
        }
        try {
            menuService.assignRestaurant(staff, selected);
        } catch (InvalidOperationException e) {
            AlertHelper.showError("Cannot Link Restaurant", e.getMessage());
        }
        loadRestaurant();
    }

    // ------------------------------------------------------------------ orders tab

    private void setupOrdersTab() {
        orderFilterComboBox.getItems().setAll(FILTER_ACTIVE, FILTER_NEW, FILTER_PREPARING, FILTER_DONE, FILTER_ALL);
        orderFilterComboBox.setValue(FILTER_ACTIVE);
        orderFilterComboBox.valueProperty().addListener((obs, oldValue, newValue) -> refreshOrders());

        ordersTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        orderIdColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getOrderId()));
        orderTimeColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(
                FormatUtil.formatShortDateTime(c.getValue().getOrderDate())));
        orderCustomerColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getCustomer().getUserName()));
        orderTotalColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(
                FormatUtil.formatCurrency(c.getValue().getTotalAmount())));
        orderStatusColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getStatus()));
        orderStatusColumn.setCellFactory(column -> new StatusBadge.Cell<>());

        ordersTable.setItems(orders);
        ordersTable.getSelectionModel().selectedItemProperty()
                .addListener((obs, oldOrder, newOrder) -> showOrderDetails(newOrder));
        showOrderDetails(null);
    }

    /** Reloads this restaurant's orders; also called every few seconds by the auto-refresh timer. */
    private void refreshOrders() {
        if (restaurant == null) {
            return;
        }
        Order selected = ordersTable.getSelectionModel().getSelectedItem();
        List<Order> all = DataStore.getInstance().findOrdersByRestaurant(restaurant);
        String filter = orderFilterComboBox.getValue();
        List<Order> visible = all.stream()
                .filter(order -> matchesFilter(order, filter))
                .sorted(Comparator.comparing(Order::getOrderDate).reversed())
                .collect(Collectors.toList());
        orders.setAll(visible);
        ordersTable.refresh();

        long newCount = all.stream().filter(StaffController::isNewOrder).count();
        orderCountLabel.setText(visible.size() + " shown • " + newCount + " new");
        if (selected != null && orders.contains(selected)) {
            ordersTable.getSelectionModel().select(selected);
        }
        showOrderDetails(ordersTable.getSelectionModel().getSelectedItem());
    }

    static boolean isNewOrder(Order order) {
        return Order.STATUS_PENDING.equals(order.getStatus()) || Order.STATUS_CONFIRMED.equals(order.getStatus());
    }

    static boolean matchesFilter(Order order, String filter) {
        if (filter == null || FILTER_ALL.equals(filter)) {
            return true;
        }
        switch (filter) {
            case FILTER_NEW:
                return isNewOrder(order);
            case FILTER_PREPARING:
                return Order.STATUS_PREPARING.equals(order.getStatus());
            case FILTER_DONE:
                return !order.isActive();
            case FILTER_ACTIVE:
            default:
                return order.isActive();
        }
    }

    private void showOrderDetails(Order order) {
        boolean hasOrder = order != null;
        noOrderSelectedLabel.setVisible(!hasOrder);
        noOrderSelectedLabel.setManaged(!hasOrder);
        orderDetailsBox.setVisible(hasOrder);
        orderDetailsBox.setManaged(hasOrder);
        if (!hasOrder) {
            return;
        }
        detailOrderIdLabel.setText(order.getOrderId());
        StatusBadge.apply(detailStatusLabel, order.getStatus());
        detailCustomerLabel.setText(order.getCustomer().getUserName() + " • " + order.getCustomer().getPhone());
        detailAddressLabel.setText(order.getDeliveryAddress());
        Payment payment = order.getPayment();
        detailPaymentLabel.setText(payment == null
                ? "Cash on delivery"
                : FormatUtil.formatStatus(payment.getStatus()) + " online");
        detailDriverLabel.setText(order.getDriver() == null ? "Not assigned" : order.getDriver().getUserName());
        detailItemsList.getItems().setAll(order.getItems().stream()
                .map(item -> item.getQuantity() + " × " + item.getMenuItem().getName())
                .collect(Collectors.toList()));
        detailTotalLabel.setText(FormatUtil.formatCurrency(order.getTotalAmount()));

        boolean isNew = isNewOrder(order);
        setButtonShown(acceptOrderButton, isNew);
        setButtonShown(rejectOrderButton, isNew);
        setButtonShown(readyOrderButton, Order.STATUS_PREPARING.equals(order.getStatus()));
    }

    private static void setButtonShown(Button button, boolean shown) {
        button.setVisible(shown);
        button.setManaged(shown);
    }

    @FXML
    private void handleAcceptOrder() {
        Order order = requireSelectedOrder();
        if (order == null) {
            return;
        }
        try {
            orderService.acceptOrder(order);
        } catch (InvalidOperationException e) {
            AlertHelper.showError("Cannot Accept Order", e.getMessage());
        }
        refreshOrders();
    }

    @FXML
    private void handleMarkReady() {
        Order order = requireSelectedOrder();
        if (order == null) {
            return;
        }
        try {
            orderService.markOrderReady(order);
            AlertHelper.showSuccess("Order Ready", order.getOrderId() + " is ready. Drivers can now pick it up.");
        } catch (InvalidOperationException e) {
            AlertHelper.showError("Cannot Update Order", e.getMessage());
        }
        refreshOrders();
    }

    @FXML
    private void handleRejectOrder() {
        Order order = requireSelectedOrder();
        if (order == null) {
            return;
        }
        if (!AlertHelper.showConfirmation("Reject Order", "Reject " + order.getOrderId() + "? The customer will see it as cancelled.")) {
            return;
        }
        try {
            orderService.rejectOrder(order);
        } catch (InvalidOperationException e) {
            AlertHelper.showError("Cannot Reject Order", e.getMessage());
        }
        refreshOrders();
    }

    private Order requireSelectedOrder() {
        Order order = ordersTable.getSelectionModel().getSelectedItem();
        if (order == null) {
            AlertHelper.showWarning("No Order Selected", "Please select an order first.");
        }
        return order;
    }

    // ------------------------------------------------------------------ menu tab

    private void setupMenuTab() {
        menuTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        itemIdColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getItemId()));
        itemNameColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getName()));
        itemDescriptionColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getDescription()));
        itemPriceColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(FormatUtil.formatCurrency(c.getValue().getPrice())));
        itemAvailableColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().isAvailable() ? STATUS_AVAILABLE : STATUS_SOLD_OUT));
        itemAvailableColumn.setCellFactory(column -> new StatusBadge.Cell<>());

        menuTable.setItems(menuItems);
        menuTable.getSelectionModel().selectedItemProperty()
                .addListener((obs, oldItem, newItem) -> fillForm(newItem));
        fillForm(null);
    }

    private void refreshMenu() {
        MenuItem selected = menuTable.getSelectionModel().getSelectedItem();
        menuItems.setAll(restaurant.getMenu().getItems());
        menuTable.refresh();
        long available = menuItems.stream().filter(MenuItem::isAvailable).count();
        menuCountLabel.setText(menuItems.size() + " item(s) • " + available + " available");
        if (selected != null && menuItems.contains(selected)) {
            menuTable.getSelectionModel().select(selected);
        } else {
            menuTable.getSelectionModel().clearSelection();
        }
    }

    private void fillForm(MenuItem item) {
        boolean editing = item != null;
        formTitleLabel.setText(editing ? "Edit " + item.getItemId() : "Add New Item");
        addItemButton.setDisable(editing);
        saveItemButton.setDisable(!editing);
        deleteItemButton.setDisable(!editing);
        if (!editing) {
            itemNameField.clear();
            itemDescriptionArea.clear();
            itemPriceField.clear();
            itemAvailableCheckBox.setSelected(true);
            return;
        }
        itemNameField.setText(item.getName());
        itemDescriptionArea.setText(item.getDescription());
        itemPriceField.setText(new DecimalFormat("0.##").format(item.getPrice()));
        itemAvailableCheckBox.setSelected(item.isAvailable());
    }

    @FXML
    private void handleAddItem() {
        try {
            MenuItem item = menuService.addMenuItem(restaurant, itemNameField.getText(), itemDescriptionArea.getText(),
                    itemPriceField.getText(), itemAvailableCheckBox.isSelected());
            refreshMenu();
            fillForm(null);
            AlertHelper.showSuccess("Item Added", "\"" + item.getName() + "\" has been added to the menu.");
        } catch (InvalidInputException e) {
            AlertHelper.showWarning("Invalid Menu Item", e.getMessage());
        }
    }

    @FXML
    private void handleSaveItem() {
        MenuItem selected = menuTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            AlertHelper.showWarning("No Item Selected", "Please select a menu item to edit.");
            return;
        }
        try {
            menuService.updateMenuItem(restaurant, selected.getItemId(), itemNameField.getText(),
                    itemDescriptionArea.getText(), itemPriceField.getText(), itemAvailableCheckBox.isSelected());
            refreshMenu();
            AlertHelper.showSuccess("Item Updated", "\"" + selected.getName() + "\" has been updated.");
        } catch (InvalidInputException e) {
            AlertHelper.showWarning("Invalid Menu Item", e.getMessage());
        } catch (ItemNotFoundException e) {
            AlertHelper.showError("Item Not Found", e.getMessage());
            refreshMenu();
        }
    }

    @FXML
    private void handleDeleteItem() {
        MenuItem selected = menuTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            AlertHelper.showWarning("No Item Selected", "Please select a menu item to delete.");
            return;
        }
        if (!AlertHelper.showConfirmation("Delete Item", "Delete \"" + selected.getName() + "\" from the menu?")) {
            return;
        }
        try {
            menuService.removeMenuItem(restaurant, selected.getItemId());
        } catch (ItemNotFoundException e) {
            AlertHelper.showError("Item Not Found", e.getMessage());
        }
        refreshMenu();
        fillForm(null);
    }

    @FXML
    private void handleClearForm() {
        menuTable.getSelectionModel().clearSelection();
        fillForm(null);
    }

    // ------------------------------------------------------------------ navigation

    @FXML
    private void handleRefresh() {
        if (restaurant == null) {
            loadRestaurant();
            return;
        }
        refreshOrders();
        refreshMenu();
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
