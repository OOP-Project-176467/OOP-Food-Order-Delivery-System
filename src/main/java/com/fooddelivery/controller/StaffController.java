package com.fooddelivery.controller;

import com.fooddelivery.MainApp;
import com.fooddelivery.exception.InvalidInputException;
import com.fooddelivery.exception.InvalidOperationException;
import com.fooddelivery.exception.ItemNotFoundException;
import com.fooddelivery.model.order.Order;
import com.fooddelivery.model.order.OrderStatus;
import com.fooddelivery.model.payment.Payment;
import com.fooddelivery.model.payment.Review;
import com.fooddelivery.model.restaurant.MenuChangeRequest;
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
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.text.DecimalFormat;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

/**
 * Controller for StaffView.fxml:
 * - Manager: modifies Menu directly, confirms/rejects Menu Change Requests, monitors orders, opens team management.
 * - Staff: records incoming orders (sends to kitchen), confirms cooked orders to notify ready, requests menu changes.
 * - Chef: receives kitchen orders from Staff, marks cooking completed for Staff to report, requests menu changes.
 */
public class StaffController {
    static final String STATUS_AVAILABLE = "AVAILABLE";
    static final String STATUS_SOLD_OUT = "SOLD_OUT";
    private static final DateTimeFormatter REVIEW_DATE_FORMAT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    @FXML private BorderPane rootPane;
    @FXML private Label welcomeLabel;
    @FXML private Label restaurantChip;
    @FXML private ComboBox<Restaurant> managerRestaurantComboBox;
    @FXML private Button newRestaurantButton;
    @FXML private Button manageTeamButton;
    @FXML private ScrollPane createRestaurantBox;
    @FXML private Label createRestaurantTitleLabel;
    @FXML private TextField newRestaurantNameField;
    @FXML private TextField newRestaurantAddressField;
    @FXML private Button cancelCreateRestaurantButton;
    @FXML private VBox unassignedNoticeBox;
    @FXML private TabPane mainTabPane;
    @FXML private Tab ordersTab;
    @FXML private Tab menuTab;
    @FXML private Tab menuRequestsTab;
    @FXML private Tab reviewsTab;

    @FXML private Label ordersSectionTitleLabel;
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
    @FXML private Label orderActionHintLabel;
    @FXML private Button acceptOrderButton;
    @FXML private Button cookedOrderButton;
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
    @FXML private Label menuFormSubtitleLabel;
    @FXML private TextField itemNameField;
    @FXML private TextArea itemDescriptionArea;
    @FXML private TextField itemPriceField;
    @FXML private CheckBox itemAvailableCheckBox;
    @FXML private VBox requestNoteBox;
    @FXML private TextField itemRequestNoteField;
    @FXML private Button addItemButton;
    @FXML private Button saveItemButton;
    @FXML private Button deleteItemButton;

    @FXML private Label requestsSectionTitleLabel;
    @FXML private Label requestCountLabel;
    @FXML private ComboBox<String> requestFilterComboBox;
    @FXML private TableView<MenuChangeRequest> requestsTable;
    @FXML private TableColumn<MenuChangeRequest, String> requestIdColumn;
    @FXML private TableColumn<MenuChangeRequest, String> requestTypeColumn;
    @FXML private TableColumn<MenuChangeRequest, String> requestByColumn;
    @FXML private TableColumn<MenuChangeRequest, String> requestItemColumn;
    @FXML private TableColumn<MenuChangeRequest, String> requestStatusColumn;
    @FXML private Label noRequestSelectedLabel;
    @FXML private VBox requestDetailsBox;
    @FXML private Label detailRequestIdLabel;
    @FXML private Label detailRequestTypeLabel;
    @FXML private Label detailRequestStatusLabel;
    @FXML private Label detailRequestByLabel;
    @FXML private Label detailRequestTimeLabel;
    @FXML private Label detailRequestTargetLabel;
    @FXML private Label detailRequestNameLabel;
    @FXML private Label detailRequestDescLabel;
    @FXML private Label detailRequestPriceLabel;
    @FXML private Label detailRequestAvailLabel;
    @FXML private Label detailRequestNoteLabel;
    @FXML private Label detailRequestReviewedLabel;
    @FXML private Button approveRequestButton;
    @FXML private Button rejectRequestButton;

    @FXML private Label reviewsSummaryLabel;
    @FXML private Label restaurantRatingBadge;
    @FXML private ComboBox<String> reviewRatingFilterComboBox;
    @FXML private ListView<Order> reviewsListView;
    @FXML private Label noReviewSelectedLabel;
    @FXML private VBox reviewDetailsBox;
    @FXML private Label detailReviewOrderIdLabel;
    @FXML private Label detailReviewRatingBadge;
    @FXML private Label detailReviewCustomerLabel;
    @FXML private Label detailReviewDateLabel;
    @FXML private Label detailReviewOrderDateLabel;
    @FXML private Label detailReviewOrderTotalLabel;
    @FXML private Label detailReviewCommentLabel;
    @FXML private ListView<String> detailReviewItemsList;

    private final OrderService orderService = new OrderService();
    private final MenuService menuService = new MenuService();
    private final ObservableList<Order> orders = FXCollections.observableArrayList();
    private final ObservableList<MenuItem> menuItems = FXCollections.observableArrayList();
    private final ObservableList<MenuChangeRequest> menuRequests = FXCollections.observableArrayList();
    private final ObservableList<Order> reviewedOrders = FXCollections.observableArrayList();
    private RestaurantStaff staff;
    private Restaurant restaurant;
    private boolean creatingNewRestaurant = false;
    private boolean updatingRestaurantPicker = false;
    private boolean refreshingMenu = false;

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
        setupMenuRequestsTab();
        setupReviewsTab();
        setupRestaurantPicker();

        loadRestaurant();
        ViewRefresher.attach(rootPane, () -> {
            if (DataStore.getInstance().syncFromDatabase()) {
                refreshLiveData();
            }
        });
    }

    // ------------------------------------------------------------------ restaurant selection & creation

    private void setupRestaurantPicker() {
        managerRestaurantComboBox.setCellFactory(list -> new RestaurantCell());
        managerRestaurantComboBox.setButtonCell(new RestaurantCell());
        managerRestaurantComboBox.valueProperty().addListener((obs, oldRes, newRes) -> {
            if (updatingRestaurantPicker || newRes == null) {
                return;
            }
            restaurant = newRes;
            AppSession.getInstance().setCurrentRestaurant(newRes);
            creatingNewRestaurant = false;
            updateWorkspaceVisibility(true);
            refreshLiveData();
        });
    }

    private void loadRestaurant() {
        List<Restaurant> managed = menuService.findRestaurantsOf(staff);
        boolean hasAny = !managed.isEmpty();

        if (!hasAny) {
            restaurant = null;
            AppSession.getInstance().setCurrentRestaurant(null);
            creatingNewRestaurant = staff.canCreateRestaurant();
            updateWorkspaceVisibility(false);
            return;
        }

        Restaurant preferred = AppSession.getInstance().getCurrentRestaurant();
        if (preferred != null && managed.contains(preferred)) {
            restaurant = managed.get(managed.indexOf(preferred));
        } else if (restaurant != null && managed.contains(restaurant)) {
            restaurant = managed.get(managed.indexOf(restaurant));
        } else {
            restaurant = managed.get(0);
        }
        AppSession.getInstance().setCurrentRestaurant(restaurant);

        if (staff.canCreateRestaurant()) {
            updatingRestaurantPicker = true;
            try {
                managerRestaurantComboBox.getItems().setAll(managed);
                managerRestaurantComboBox.setValue(restaurant);
            } finally {
                updatingRestaurantPicker = false;
            }
        } else {
            restaurantChip.setText(restaurant.getName());
        }

        updateWorkspaceVisibility(true);
        refreshLiveData();
    }

    private void updateWorkspaceVisibility(boolean hasRestaurant) {
        boolean isManager = staff.canCreateRestaurant();
        boolean showCreate = isManager && (!hasRestaurant || creatingNewRestaurant);
        boolean showUnassigned = !isManager && !hasRestaurant;
        boolean showTabs = hasRestaurant && !showCreate;

        createRestaurantBox.setVisible(showCreate);
        createRestaurantBox.setManaged(showCreate);
        if (showCreate) {
            createRestaurantTitleLabel.setText(hasRestaurant ? "Create Another Restaurant" : "Create Your Restaurant");
            setButtonShown(cancelCreateRestaurantButton, hasRestaurant);
        }

        unassignedNoticeBox.setVisible(showUnassigned);
        unassignedNoticeBox.setManaged(showUnassigned);
        mainTabPane.setVisible(showTabs);
        mainTabPane.setManaged(showTabs);

        boolean showChip = !isManager && hasRestaurant;
        restaurantChip.setVisible(showChip);
        restaurantChip.setManaged(showChip);

        boolean showPicker = isManager && hasRestaurant;
        managerRestaurantComboBox.setVisible(showPicker);
        managerRestaurantComboBox.setManaged(showPicker);
        setButtonShown(newRestaurantButton, showPicker && !showCreate);
        setButtonShown(manageTeamButton, hasRestaurant && staff.canManageStaff());
    }

    @FXML
    private void handleShowCreateRestaurant() {
        if (!staff.canCreateRestaurant()) {
            return;
        }
        creatingNewRestaurant = true;
        newRestaurantNameField.clear();
        newRestaurantAddressField.clear();
        updateWorkspaceVisibility(restaurant != null);
    }

    @FXML
    private void handleCancelCreateRestaurant() {
        if (restaurant == null) {
            return;
        }
        creatingNewRestaurant = false;
        updateWorkspaceVisibility(true);
    }

    @FXML
    private void handleCreateRestaurant() {
        try {
            Restaurant created = menuService.createRestaurant(
                    staff, newRestaurantNameField.getText(), newRestaurantAddressField.getText());
            newRestaurantNameField.clear();
            newRestaurantAddressField.clear();
            creatingNewRestaurant = false;
            restaurant = created;
            AppSession.getInstance().setCurrentRestaurant(created);
            AlertHelper.showSuccess("Restaurant Created",
                    "\"" + created.getName() + "\" (" + created.getRestaurantId()
                            + ") has been created under your manager account.");
            loadRestaurant();
        } catch (InvalidInputException e) {
            AlertHelper.showWarning("Invalid Restaurant", e.getMessage());
        } catch (InvalidOperationException e) {
            AlertHelper.showError("Cannot Create Restaurant", e.getMessage());
        }
    }

    // ------------------------------------------------------------------ orders tab

    private boolean isKitchenOnlyRole() {
        return staff.canMarkCookingDone() && !staff.canAcceptOrRejectOrder();
    }

    private void setupOrdersTab() {
        if (isKitchenOnlyRole()) {
            ordersTab.setText("Kitchen Queue");
            ordersSectionTitleLabel.setText("Cooking Requests from Staff");
            orderFilterComboBox.getItems().setAll(
                    OrderService.FILTER_PREPARING,
                    OrderService.FILTER_COOKED,
                    OrderService.FILTER_ACTIVE,
                    OrderService.FILTER_DONE,
                    OrderService.FILTER_ALL
            );
            orderFilterComboBox.setValue(OrderService.FILTER_PREPARING);
        } else {
            ordersTab.setText(staff.canAcceptOrRejectOrder() ? "Incoming Orders" : "Orders Monitor");
            ordersSectionTitleLabel.setText(staff.canAcceptOrRejectOrder() ? "Orders" : "Restaurant Orders");
            orderFilterComboBox.getItems().setAll(
                    OrderService.FILTER_ACTIVE,
                    OrderService.FILTER_NEW,
                    OrderService.FILTER_COOKED,
                    OrderService.FILTER_PREPARING,
                    OrderService.FILTER_DONE,
                    OrderService.FILTER_ALL
            );
            orderFilterComboBox.setValue(OrderService.FILTER_ACTIVE);
        }
        orderFilterComboBox.valueProperty().addListener((obs, oldValue, newValue) -> refreshOrders());

        ordersTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        orderIdColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getOrderId()));
        orderTimeColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(
                FormatUtil.formatShortDateTime(c.getValue().getOrderDate())));
        orderCustomerColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getCustomer().getUserName()));
        orderTotalColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(
                FormatUtil.formatCurrency(c.getValue().getTotalAmount())));
        orderStatusColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getStatus().name()));
        orderStatusColumn.setCellFactory(column -> new StatusBadge.Cell<>());

        ordersTable.setItems(orders);
        ordersTable.getSelectionModel().selectedItemProperty()
                .addListener((obs, oldOrder, newOrder) -> showOrderDetails(newOrder));
        showOrderDetails(null);
    }

    private void refreshLiveData() {
        DataStore.getInstance().findUserById(staff.getUserId())
                .filter(RestaurantStaff.class::isInstance)
                .map(RestaurantStaff.class::cast)
                .ifPresent(freshStaff -> {
                    staff = freshStaff;
                    AppSession.getInstance().refreshCurrentUser(freshStaff);
                });

        List<Restaurant> managed = menuService.findRestaurantsOf(staff);
        if (managed.isEmpty()) {
            restaurant = null;
            AppSession.getInstance().setCurrentRestaurant(null);
            if (!creatingNewRestaurant) {
                creatingNewRestaurant = staff.canCreateRestaurant();
                updateWorkspaceVisibility(false);
            }
            return;
        }

        String currentId = restaurant == null ? null : restaurant.getRestaurantId();
        Restaurant matched = null;
        if (currentId != null) {
            for (Restaurant candidate : managed) {
                if (candidate.getRestaurantId().equals(currentId)) {
                    matched = candidate;
                    break;
                }
            }
        }
        restaurant = matched != null ? matched : managed.get(0);
        AppSession.getInstance().setCurrentRestaurant(restaurant);

        if (staff.canCreateRestaurant()) {
            updatingRestaurantPicker = true;
            try {
                if (hasRestaurantListChanged(managerRestaurantComboBox.getItems(), managed)) {
                    managerRestaurantComboBox.getItems().setAll(managed);
                }
                managerRestaurantComboBox.setValue(restaurant);
            } finally {
                updatingRestaurantPicker = false;
            }
        } else {
            restaurantChip.setText(restaurant.getName());
        }

        if (creatingNewRestaurant) {
            return;
        }
        updateWorkspaceVisibility(true);
        refreshOrders();
        refreshMenu();
        refreshMenuRequests();
        refreshReviews();
    }

    private static boolean hasRestaurantListChanged(List<Restaurant> existing, List<Restaurant> latest) {
        if (existing.size() != latest.size()) {
            return true;
        }
        for (int i = 0; i < existing.size(); i++) {
            Restaurant a = existing.get(i);
            Restaurant b = latest.get(i);
            if (!a.getRestaurantId().equals(b.getRestaurantId())
                    || !a.getName().equals(b.getName())
                    || !a.getAddress().equals(b.getAddress())) {
                return true;
            }
        }
        return false;
    }

    /** Reloads this restaurant's orders; also called every few seconds by the auto-refresh timer. */
    private void refreshOrders() {
        if (restaurant == null) {
            return;
        }
        Order selected = ordersTable.getSelectionModel().getSelectedItem();
        String selectedOrderId = selected == null ? null : selected.getOrderId();
        List<Order> visible = orderService.getRestaurantOrdersForStaff(staff, restaurant, orderFilterComboBox.getValue());
        orders.setAll(visible);
        ordersTable.refresh();

        if (isKitchenOnlyRole()) {
            long toCook = orderService.countPreparingOrders(restaurant);
            long cooked = orderService.countCookedOrders(restaurant);
            orderCountLabel.setText(visible.size() + " shown • " + toCook + " to cook • " + cooked + " awaiting staff");
            ordersTab.setText(toCook > 0 ? "Kitchen Queue (" + toCook + ")" : "Kitchen Queue");
        } else {
            long newCount = orderService.countNewOrders(restaurant);
            long cookedCount = orderService.countCookedOrders(restaurant);
            orderCountLabel.setText(visible.size() + " shown • " + newCount + " new • " + cookedCount + " cooked (notify driver)");
            if (staff.canAcceptOrRejectOrder()) {
                long attention = newCount + cookedCount;
                ordersTab.setText(attention > 0 ? "Incoming Orders (" + attention + ")" : "Incoming Orders");
            }
        }

        Order freshSelected = null;
        if (selectedOrderId != null) {
            for (int i = 0; i < orders.size(); i++) {
                if (orders.get(i).getOrderId().equals(selectedOrderId)) {
                    freshSelected = orders.get(i);
                    ordersTable.getSelectionModel().select(i);
                    break;
                }
            }
        }
        showOrderDetails(freshSelected);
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

        boolean isNew = OrderService.isNewOrder(order);
        boolean isPreparing = order.getStatus() == OrderStatus.PREPARING;
        boolean isCooked = order.getStatus() == OrderStatus.COOKED;

        setButtonShown(acceptOrderButton, isNew && staff.canAcceptOrRejectOrder());
        setButtonShown(rejectOrderButton, isNew && staff.canAcceptOrRejectOrder());
        setButtonShown(cookedOrderButton, isPreparing && staff.canMarkCookingDone());
        setButtonShown(readyOrderButton, isCooked && staff.canConfirmCookedOrder());

        String hint = resolveOrderActionHint(order);
        boolean showHint = hint != null && !hint.isBlank();
        orderActionHintLabel.setText(showHint ? hint : "");
        orderActionHintLabel.setVisible(showHint);
        orderActionHintLabel.setManaged(showHint);
    }

    private String resolveOrderActionHint(Order order) {
        if (staff.canManageMenu() && !staff.canAcceptOrRejectOrder() && !staff.canMarkCookingDone()) {
            return "Monitoring view: Staff records & reports orders, and Chef handles cooking.";
        }
        if (staff.canConfirmCookedOrder()) {
            if (order.getStatus() == OrderStatus.PREPARING) {
                return "Sent to kitchen — waiting for Chef to finish cooking.";
            }
            if (order.getStatus() == OrderStatus.COOKED) {
                return "Chef marked cooking completed — confirm below to set Waiting for Driver.";
            }
        }
        if (staff.canMarkCookingDone()) {
            if (order.getStatus() == OrderStatus.PREPARING) {
                return "Cooking request from Staff — mark completed once cooked so Staff can request driver pickup.";
            }
            if (order.getStatus() == OrderStatus.COOKED) {
                return "Waiting for a Staff member to confirm and notify drivers.";
            }
        }
        return "";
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
            orderService.acceptOrder(staff, order);
            AlertHelper.showSuccess("Sent to Kitchen", order.getOrderId() + " has been recorded and sent to Chef for cooking.");
        } catch (InvalidOperationException e) {
            AlertHelper.showError("Cannot Accept Order", e.getMessage());
        }
        refreshOrders();
    }

    @FXML
    private void handleMarkCooked() {
        Order order = requireSelectedOrder();
        if (order == null) {
            return;
        }
        try {
            orderService.markOrderCooked(staff, order);
            AlertHelper.showSuccess("Cooking Completed", order.getOrderId()
                    + " has been marked as cooked. Staff has been notified to confirm and report ready.");
        } catch (InvalidOperationException e) {
            AlertHelper.showError("Cannot Update Order", e.getMessage());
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
            orderService.markOrderReady(staff, order);
            AlertHelper.showSuccess("Waiting for Driver", order.getOrderId() + " is now waiting for a driver to pick it up.");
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
            orderService.rejectOrder(staff, order);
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
        boolean canRequest = staff.canRequestMenuChange();
        requestNoteBox.setVisible(canRequest);
        requestNoteBox.setManaged(canRequest);
        if (canRequest) {
            menuFormSubtitleLabel.setText("Only the Manager can modify the menu directly. Submit a request and the Manager only needs to confirm it.");
            menuFormSubtitleLabel.setVisible(true);
            menuFormSubtitleLabel.setManaged(true);
            addItemButton.setText("Request Add Item");
            saveItemButton.setText("Request Update");
            deleteItemButton.setText("Request Delete");
        } else {
            menuFormSubtitleLabel.setVisible(false);
            menuFormSubtitleLabel.setManaged(false);
            addItemButton.setText("Add Item");
            saveItemButton.setText("Save Changes");
            deleteItemButton.setText("Delete");
        }

        menuTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        itemIdColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getItemId()));
        itemNameColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getName()));
        itemDescriptionColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getDescription()));
        itemPriceColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(FormatUtil.formatCurrency(c.getValue().getPrice())));
        itemAvailableColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().isAvailable() ? STATUS_AVAILABLE : STATUS_SOLD_OUT));
        itemAvailableColumn.setCellFactory(column -> new StatusBadge.Cell<>());

        menuTable.setItems(menuItems);
        menuTable.getSelectionModel().selectedItemProperty()
                .addListener((obs, oldItem, newItem) -> {
                    if (!refreshingMenu) {
                        fillForm(newItem);
                    }
                });
        fillForm(null);
    }

    private void refreshMenu() {
        if (restaurant == null) {
            return;
        }
        MenuItem selected = menuTable.getSelectionModel().getSelectedItem();
        String selectedItemId = selected == null ? null : selected.getItemId();
        List<MenuItem> latestItems = restaurant.getMenu().getItems();
        boolean selectionFound = false;

        refreshingMenu = true;
        try {
            menuItems.setAll(latestItems);
            menuTable.refresh();
            if (selectedItemId != null) {
                for (int i = 0; i < menuItems.size(); i++) {
                    if (menuItems.get(i).getItemId().equals(selectedItemId)) {
                        menuTable.getSelectionModel().select(i);
                        selectionFound = true;
                        break;
                    }
                }
            }
        } finally {
            refreshingMenu = false;
        }

        long available = menuItems.stream().filter(MenuItem::isAvailable).count();
        menuCountLabel.setText(menuItems.size() + " item(s) • " + available + " available");
        if (selectedItemId != null && !selectionFound) {
            fillForm(null);
        }
    }

    private void fillForm(MenuItem item) {
        boolean editing = item != null;
        if (staff.canRequestMenuChange()) {
            formTitleLabel.setText(editing ? "Request Change: " + item.getItemId() : "Request New Menu Item");
        } else {
            formTitleLabel.setText(editing ? "Edit " + item.getItemId() : "Add New Item");
        }
        addItemButton.setDisable(editing);
        saveItemButton.setDisable(!editing);
        deleteItemButton.setDisable(!editing);
        if (!editing) {
            itemNameField.clear();
            itemDescriptionArea.clear();
            itemPriceField.clear();
            itemAvailableCheckBox.setSelected(true);
            itemRequestNoteField.clear();
            return;
        }
        itemNameField.setText(item.getName());
        itemDescriptionArea.setText(item.getDescription());
        itemPriceField.setText(new DecimalFormat("0.##").format(item.getPrice()));
        itemAvailableCheckBox.setSelected(item.isAvailable());
        itemRequestNoteField.clear();
    }

    @FXML
    private void handleAddItem() {
        if (staff.canRequestMenuChange()) {
            try {
                MenuChangeRequest req = menuService.requestAddMenuItem(
                        staff, restaurant, itemNameField.getText(), itemDescriptionArea.getText(),
                        itemPriceField.getText(), itemAvailableCheckBox.isSelected(), itemRequestNoteField.getText());
                fillForm(null);
                refreshMenuRequests();
                AlertHelper.showSuccess("Request Sent", "Request " + req.getRequestId()
                        + " to add \"" + req.getItemName() + "\" has been sent to the Manager for confirmation.");
            } catch (InvalidInputException e) {
                AlertHelper.showWarning("Invalid Menu Request", e.getMessage());
            } catch (InvalidOperationException e) {
                AlertHelper.showError("Permission Denied", e.getMessage());
            }
            return;
        }

        try {
            MenuItem item = menuService.addMenuItem(staff, restaurant, itemNameField.getText(), itemDescriptionArea.getText(),
                    itemPriceField.getText(), itemAvailableCheckBox.isSelected());
            refreshMenu();
            fillForm(null);
            AlertHelper.showSuccess("Item Added", "\"" + item.getName() + "\" has been added to the menu.");
        } catch (InvalidInputException e) {
            AlertHelper.showWarning("Invalid Menu Item", e.getMessage());
        } catch (InvalidOperationException e) {
            AlertHelper.showError("Permission Denied", e.getMessage());
        }
    }

    @FXML
    private void handleSaveItem() {
        MenuItem selected = menuTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            AlertHelper.showWarning("No Item Selected", "Please select a menu item first.");
            return;
        }
        if (staff.canRequestMenuChange()) {
            try {
                MenuChangeRequest req = menuService.requestUpdateMenuItem(
                        staff, restaurant, selected.getItemId(), itemNameField.getText(),
                        itemDescriptionArea.getText(), itemPriceField.getText(),
                        itemAvailableCheckBox.isSelected(), itemRequestNoteField.getText());
                menuTable.getSelectionModel().clearSelection();
                fillForm(null);
                refreshMenuRequests();
                AlertHelper.showSuccess("Request Sent", "Request " + req.getRequestId()
                        + " to update \"" + selected.getName() + "\" has been sent to the Manager for confirmation.");
            } catch (InvalidInputException e) {
                AlertHelper.showWarning("Invalid Menu Request", e.getMessage());
            } catch (ItemNotFoundException e) {
                AlertHelper.showError("Item Not Found", e.getMessage());
                refreshMenu();
            } catch (InvalidOperationException e) {
                AlertHelper.showError("Permission Denied", e.getMessage());
            }
            return;
        }

        try {
            menuService.updateMenuItem(staff, restaurant, selected.getItemId(), itemNameField.getText(),
                    itemDescriptionArea.getText(), itemPriceField.getText(), itemAvailableCheckBox.isSelected());
            refreshMenu();
            AlertHelper.showSuccess("Item Updated", "\"" + selected.getName() + "\" has been updated.");
        } catch (InvalidInputException e) {
            AlertHelper.showWarning("Invalid Menu Item", e.getMessage());
        } catch (ItemNotFoundException e) {
            AlertHelper.showError("Item Not Found", e.getMessage());
            refreshMenu();
        } catch (InvalidOperationException e) {
            AlertHelper.showError("Permission Denied", e.getMessage());
        }
    }

    @FXML
    private void handleDeleteItem() {
        MenuItem selected = menuTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            AlertHelper.showWarning("No Item Selected", "Please select a menu item first.");
            return;
        }
        if (staff.canRequestMenuChange()) {
            if (!AlertHelper.showConfirmation("Request Delete Item",
                    "Send a request to the Manager to delete \"" + selected.getName() + "\" from the menu?")) {
                return;
            }
            try {
                MenuChangeRequest req = menuService.requestDeleteMenuItem(
                        staff, restaurant, selected.getItemId(), itemRequestNoteField.getText());
                menuTable.getSelectionModel().clearSelection();
                fillForm(null);
                refreshMenuRequests();
                AlertHelper.showSuccess("Request Sent", "Request " + req.getRequestId()
                        + " to delete \"" + selected.getName() + "\" has been sent to the Manager for confirmation.");
            } catch (ItemNotFoundException e) {
                AlertHelper.showError("Item Not Found", e.getMessage());
                refreshMenu();
            } catch (InvalidOperationException e) {
                AlertHelper.showError("Permission Denied", e.getMessage());
            }
            return;
        }

        if (!AlertHelper.showConfirmation("Delete Item", "Delete \"" + selected.getName() + "\" from the menu?")) {
            return;
        }
        try {
            menuService.removeMenuItem(staff, restaurant, selected.getItemId());
        } catch (ItemNotFoundException e) {
            AlertHelper.showError("Item Not Found", e.getMessage());
        } catch (InvalidOperationException e) {
            AlertHelper.showError("Permission Denied", e.getMessage());
        }
        refreshMenu();
        fillForm(null);
    }

    @FXML
    private void handleClearForm() {
        menuTable.getSelectionModel().clearSelection();
        fillForm(null);
    }

    // ------------------------------------------------------------------ menu requests tab

    private void setupMenuRequestsTab() {
        boolean isManager = staff.canManageMenu();
        menuRequestsTab.setText(isManager ? "Menu Requests" : "My Menu Requests");
        requestsSectionTitleLabel.setText(isManager ? "Menu Change Requests" : "My Menu Change Requests");

        requestFilterComboBox.getItems().setAll(
                MenuService.REQUEST_FILTER_PENDING,
                MenuService.REQUEST_FILTER_APPROVED,
                MenuService.REQUEST_FILTER_REJECTED,
                MenuService.REQUEST_FILTER_ALL
        );
        requestFilterComboBox.setValue(isManager ? MenuService.REQUEST_FILTER_PENDING : MenuService.REQUEST_FILTER_ALL);
        requestFilterComboBox.valueProperty().addListener((obs, oldVal, newVal) -> refreshMenuRequests());

        requestsTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        requestIdColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getRequestId()));
        requestTypeColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getChangeType().name()));
        requestTypeColumn.setCellFactory(column -> new StatusBadge.Cell<>());
        requestByColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(
                c.getValue().getRequestedByUsername() + " (" + c.getValue().getRequestedByRole() + ")"));
        requestItemColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getItemName()));
        requestStatusColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getStatus().name()));
        requestStatusColumn.setCellFactory(column -> new StatusBadge.Cell<>());

        requestsTable.setItems(menuRequests);
        requestsTable.getSelectionModel().selectedItemProperty()
                .addListener((obs, oldReq, newReq) -> showRequestDetails(newReq));
        showRequestDetails(null);
    }

    private void refreshMenuRequests() {
        if (restaurant == null) {
            return;
        }
        MenuChangeRequest selected = requestsTable.getSelectionModel().getSelectedItem();
        String selectedRequestId = selected == null ? null : selected.getRequestId();
        List<MenuChangeRequest> visible = staff.canManageMenu()
                ? menuService.getMenuChangeRequests(restaurant, requestFilterComboBox.getValue())
                : menuService.getMenuChangeRequestsByRequester(staff, requestFilterComboBox.getValue());
        menuRequests.setAll(visible);
        requestsTable.refresh();

        if (staff.canManageMenu()) {
            long pending = menuService.countPendingMenuChangeRequests(restaurant);
            requestCountLabel.setText(visible.size() + " shown • " + pending + " pending confirmation");
            menuRequestsTab.setText(pending > 0 ? "Menu Requests (" + pending + ")" : "Menu Requests");
        } else {
            long myPending = visible.stream().filter(MenuChangeRequest::isPending).count();
            requestCountLabel.setText(visible.size() + " request(s) • " + myPending + " pending");
        }

        MenuChangeRequest freshSelected = null;
        if (selectedRequestId != null) {
            for (int i = 0; i < menuRequests.size(); i++) {
                if (menuRequests.get(i).getRequestId().equals(selectedRequestId)) {
                    freshSelected = menuRequests.get(i);
                    requestsTable.getSelectionModel().select(i);
                    break;
                }
            }
        }
        showRequestDetails(freshSelected);
    }

    private void showRequestDetails(MenuChangeRequest request) {
        boolean hasRequest = request != null;
        noRequestSelectedLabel.setVisible(!hasRequest);
        noRequestSelectedLabel.setManaged(!hasRequest);
        requestDetailsBox.setVisible(hasRequest);
        requestDetailsBox.setManaged(hasRequest);
        if (!hasRequest) {
            return;
        }

        detailRequestIdLabel.setText(request.getRequestId());
        StatusBadge.apply(detailRequestTypeLabel, request.getChangeType());
        StatusBadge.apply(detailRequestStatusLabel, request.getStatus());
        detailRequestByLabel.setText(request.getRequestedByUsername() + " (" + request.getRequestedByRole() + ")");
        detailRequestTimeLabel.setText(FormatUtil.formatShortDateTime(request.getCreatedAt()));
        detailRequestTargetLabel.setText(request.getTargetItemId() == null ? "New menu item" : request.getTargetItemId());
        detailRequestNameLabel.setText(request.getItemName());
        detailRequestDescLabel.setText(request.getItemDescription().isEmpty() ? "—" : request.getItemDescription());
        detailRequestPriceLabel.setText(FormatUtil.formatCurrency(request.getItemPrice()));
        detailRequestAvailLabel.setText(request.isItemAvailable() ? "Available" : "Sold out");
        detailRequestNoteLabel.setText(request.getNote().isEmpty() ? "—" : request.getNote());
        detailRequestReviewedLabel.setText(request.getReviewedByUsername() == null
                ? "Not reviewed yet"
                : request.getReviewedByUsername() + " • " + FormatUtil.formatShortDateTime(request.getReviewedAt()));

        boolean canReview = staff.canManageMenu() && request.isPending();
        setButtonShown(approveRequestButton, canReview);
        setButtonShown(rejectRequestButton, canReview);
    }

    @FXML
    private void handleApproveRequest() {
        MenuChangeRequest selected = requestsTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            AlertHelper.showWarning("No Request Selected", "Please select a menu change request first.");
            return;
        }
        try {
            menuService.approveMenuChangeRequest(staff, selected);
            refreshMenu();
            refreshMenuRequests();
            AlertHelper.showSuccess("Change Applied", "Confirmed " + selected.getRequestId()
                    + " (" + selected.getChangeType() + " \"" + selected.getItemName() + "\") and updated the menu.");
        } catch (InvalidOperationException | InvalidInputException | ItemNotFoundException e) {
            AlertHelper.showError("Cannot Apply Request", e.getMessage());
            refreshMenuRequests();
        }
    }

    @FXML
    private void handleRejectRequest() {
        MenuChangeRequest selected = requestsTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            AlertHelper.showWarning("No Request Selected", "Please select a menu change request first.");
            return;
        }
        if (!AlertHelper.showConfirmation("Reject Request",
                "Reject menu change request " + selected.getRequestId() + " (" + selected.getItemName() + ")?")) {
            return;
        }
        try {
            menuService.rejectMenuChangeRequest(staff, selected);
            refreshMenuRequests();
        } catch (InvalidOperationException e) {
            AlertHelper.showError("Cannot Reject Request", e.getMessage());
        }
    }

    // ------------------------------------------------------------------ reviews tab (Manager)

    private void setupReviewsTab() {
        if (!staff.canViewReviews()) {
            mainTabPane.getTabs().remove(reviewsTab);
            return;
        }
        reviewRatingFilterComboBox.getItems().setAll(
                MenuService.REVIEW_FILTER_ALL,
                MenuService.REVIEW_FILTER_5,
                MenuService.REVIEW_FILTER_4,
                MenuService.REVIEW_FILTER_3,
                MenuService.REVIEW_FILTER_2,
                MenuService.REVIEW_FILTER_1
        );
        reviewRatingFilterComboBox.setValue(MenuService.REVIEW_FILTER_ALL);
        reviewRatingFilterComboBox.valueProperty().addListener((obs, oldVal, newVal) -> refreshReviews());

        reviewsListView.setPlaceholder(new Label("No customer reviews for this restaurant yet."));
        reviewsListView.setItems(reviewedOrders);
        reviewsListView.setCellFactory(listView -> new ListCell<>() {
            @Override
            protected void updateItem(Order order, boolean empty) {
                super.updateItem(order, empty);
                if (empty || order == null || order.getReview() == null) {
                    setText(null);
                    setGraphic(null);
                    return;
                }
                Review review = order.getReview();
                String customerName = order.getCustomer() != null ? order.getCustomer().getUserName() : "Customer";

                Label userLabel = new Label(customerName + " • " + order.getOrderId());
                userLabel.setStyle("-fx-font-weight: bold; -fx-font-size: 13.5px; -fx-text-fill: #111827;");

                Label starsLabel = new Label(formatStarRating(review.getRating()));
                starsLabel.setStyle("-fx-font-weight: bold; -fx-font-size: 12.5px; -fx-text-fill: #B45309;");

                Region spacer = new Region();
                HBox.setHgrow(spacer, Priority.ALWAYS);

                Label dateLabel = new Label(review.getCreatedAt().format(REVIEW_DATE_FORMAT));
                dateLabel.setStyle("-fx-font-size: 11.5px; -fx-text-fill: #64748B;");

                HBox header = new HBox(8.0, userLabel, starsLabel, spacer, dateLabel);

                String rawComment = review.getComment();
                boolean hasComment = rawComment != null && !rawComment.isBlank();
                Label commentLabel = new Label(hasComment ? rawComment : "No written comment.");
                commentLabel.setWrapText(true);
                commentLabel.setStyle(hasComment
                        ? "-fx-font-size: 13px; -fx-text-fill: #334155;"
                        : "-fx-font-size: 12.5px; -fx-text-fill: #94A3B8; -fx-font-style: italic;");

                VBox box = new VBox(4.0, header, commentLabel);
                setGraphic(box);
                setText(null);
            }
        });
        reviewsListView.getSelectionModel().selectedItemProperty()
                .addListener((obs, oldOrder, newOrder) -> showReviewDetails(newOrder));
        showReviewDetails(null);
    }

    private void refreshReviews() {
        if (!staff.canViewReviews() || restaurant == null) {
            return;
        }
        Order selected = reviewsListView.getSelectionModel().getSelectedItem();
        String selectedOrderId = selected == null ? null : selected.getOrderId();

        List<Order> allReviewed = menuService.getReviewedOrders(restaurant.getRestaurantId());
        List<Order> visible = menuService.getReviewedOrders(
                restaurant.getRestaurantId(), reviewRatingFilterComboBox.getValue());
        reviewedOrders.setAll(visible);
        reviewsListView.refresh();

        double avg = menuService.calculateAverageRating(restaurant, allReviewed);
        reviewsTab.setText("Reviews (" + allReviewed.size() + ")");
        restaurantRatingBadge.setText("★ " + String.format(Locale.US, "%.1f", avg));
        if (allReviewed.isEmpty()) {
            reviewsSummaryLabel.setText("No customer reviews yet for " + restaurant.getName() + ".");
        } else {
            reviewsSummaryLabel.setText(visible.size() + " shown • " + allReviewed.size()
                    + (allReviewed.size() == 1 ? " total review" : " total reviews")
                    + " • Avg ★ " + String.format(Locale.US, "%.1f", avg));
        }

        Order freshSelected = null;
        if (selectedOrderId != null) {
            for (int i = 0; i < reviewedOrders.size(); i++) {
                if (reviewedOrders.get(i).getOrderId().equals(selectedOrderId)) {
                    freshSelected = reviewedOrders.get(i);
                    reviewsListView.getSelectionModel().select(i);
                    break;
                }
            }
        }
        if (freshSelected == null && !reviewedOrders.isEmpty()) {
            reviewsListView.getSelectionModel().selectFirst();
            freshSelected = reviewedOrders.get(0);
        }
        showReviewDetails(freshSelected);
    }

    private void showReviewDetails(Order order) {
        boolean hasReview = order != null && order.getReview() != null;
        noReviewSelectedLabel.setVisible(!hasReview);
        noReviewSelectedLabel.setManaged(!hasReview);
        reviewDetailsBox.setVisible(hasReview);
        reviewDetailsBox.setManaged(hasReview);
        if (!hasReview) {
            return;
        }
        Review review = order.getReview();
        detailReviewOrderIdLabel.setText(order.getOrderId());
        detailReviewRatingBadge.setText(formatStarRating(review.getRating()));
        detailReviewCustomerLabel.setText(order.getCustomer().getUserName() + " • " + order.getCustomer().getPhone());
        detailReviewDateLabel.setText(review.getCreatedAt().format(REVIEW_DATE_FORMAT));
        detailReviewOrderDateLabel.setText(FormatUtil.formatShortDateTime(order.getOrderDate()));
        detailReviewOrderTotalLabel.setText(FormatUtil.formatCurrency(order.getTotalAmount()));
        String comment = review.getComment();
        boolean hasComment = comment != null && !comment.isBlank();
        detailReviewCommentLabel.setText(hasComment ? comment : "Customer did not leave a written comment.");
        detailReviewItemsList.getItems().setAll(order.getItems().stream()
                .map(item -> item.getQuantity() + " × " + item.getMenuItem().getName()
                        + "  —  " + FormatUtil.formatCurrency(item.getSubtotal()))
                .collect(Collectors.toList()));
    }

    static String formatStarRating(int rating) {
        int clamped = Math.max(0, Math.min(5, rating));
        return "★".repeat(clamped) + "☆".repeat(5 - clamped) + " (" + clamped + "/5)";
    }

    // ------------------------------------------------------------------ navigation

    @FXML
    private void handleOpenStaffManagement() {
        if (!staff.canManageStaff() || restaurant == null) {
            return;
        }
        AppSession.getInstance().setCurrentRestaurant(restaurant);
        SceneManager.switchScene(SceneManager.STAFF_MANAGEMENT_VIEW, MainApp.APP_TITLE + " - Staff & Chef Accounts");
    }

    @FXML
    private void handleRefresh() {
        DataStore.getInstance().reloadFromDatabase();
        loadRestaurant();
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
