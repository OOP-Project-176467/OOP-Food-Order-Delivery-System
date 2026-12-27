package com.fooddelivery.controller;

import com.fooddelivery.MainApp;
import com.fooddelivery.model.order.Order;
import com.fooddelivery.model.order.OrderItem;
import com.fooddelivery.model.order.OrderStatus;
import com.fooddelivery.model.payment.Payment;
import com.fooddelivery.model.payment.Review;
import com.fooddelivery.model.user.Customer;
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
import javafx.scene.control.TextArea;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

import java.util.List;
import java.util.stream.Collectors;

/**
 * Controller for OrderTrackingView.fxml: the customer's order list with live status updates and reviews.
 */
public class OrderTrackingController {
    static final OrderStatus[] PROGRESS_STEPS = {
            OrderStatus.PENDING, OrderStatus.PREPARING, OrderStatus.WAITING_FOR_DRIVER,
            OrderStatus.DELIVERING, OrderStatus.DELIVERED
    };

    @FXML private BorderPane rootPane;
    @FXML private Label welcomeLabel;
    @FXML private Label orderCountLabel;
    @FXML private TableView<Order> ordersTable;
    @FXML private TableColumn<Order, String> orderIdColumn;
    @FXML private TableColumn<Order, String> restaurantColumn;
    @FXML private TableColumn<Order, String> dateColumn;
    @FXML private TableColumn<Order, String> totalColumn;
    @FXML private TableColumn<Order, String> statusColumn;

    @FXML private Label noSelectionLabel;
    @FXML private VBox detailsBox;
    @FXML private Label detailOrderIdLabel;
    @FXML private Label detailStatusLabel;
    @FXML private FlowPane progressBox;
    @FXML private Label detailRestaurantLabel;
    @FXML private Label detailAddressLabel;
    @FXML private Label detailDriverLabel;
    @FXML private Label detailPaymentLabel;
    @FXML private ListView<String> detailItemsList;
    @FXML private Label detailDiscountLabel;
    @FXML private Label detailTotalLabel;

    @FXML private Label reviewHintLabel;
    @FXML private VBox reviewFormBox;
    @FXML private HBox starBox;
    @FXML private TextArea reviewCommentArea;
    @FXML private Button submitReviewButton;

    private final OrderService orderService = new OrderService();
    private final ObservableList<Order> orders = FXCollections.observableArrayList();
    private final Button[] starButtons = new Button[5];
    private int selectedRating = 0;
    private String reviewFormOrderId;
    private Customer customer;

    @FXML
    public void initialize() {
        User user = AppSession.getInstance().getCurrentUser();
        if (!(user instanceof Customer)) {
            AppSession.getInstance().logout();
            SceneManager.switchScene(SceneManager.AUTH_VIEW, MainApp.APP_TITLE + " - Sign In");
            return;
        }
        customer = (Customer) user;
        welcomeLabel.setText("Order tracking for " + customer.getUserName());

        setupTable();
        setupStars();

        ordersTable.setItems(orders);
        ordersTable.getSelectionModel().selectedItemProperty()
                .addListener((obs, oldOrder, newOrder) -> showDetails(newOrder));

        refresh();
        if (!orders.isEmpty()) {
            ordersTable.getSelectionModel().selectFirst();
        }
        ViewRefresher.attach(rootPane, () -> {
            if (DataStore.getInstance().syncFromDatabase()) {
                refresh();
            }
        });
    }

    private void setupTable() {
        ordersTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        orderIdColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getOrderId()));
        restaurantColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getRestaurant().getName()));
        dateColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(FormatUtil.formatShortDateTime(c.getValue().getOrderDate())));
        totalColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(FormatUtil.formatCurrency(c.getValue().getTotalAmount())));
        statusColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getStatus().name()));
        statusColumn.setCellFactory(column -> new StatusBadge.Cell<>());
    }

    private void setupStars() {
        starBox.getChildren().clear();
        for (int i = 0; i < starButtons.length; i++) {
            int rating = i + 1;
            Button star = new Button("★");
            star.getStyleClass().add("star-button");
            star.setOnAction(event -> setRating(rating));
            starButtons[i] = star;
            starBox.getChildren().add(star);
        }
        setRating(0);
    }

    private void setRating(int rating) {
        selectedRating = rating;
        for (int i = 0; i < starButtons.length; i++) {
            starButtons[i].getStyleClass().remove("star-on");
            if (i < rating) {
                starButtons[i].getStyleClass().add("star-on");
            }
        }
    }

    /** Reloads the customer's orders, keeping the current selection. Called by the auto-refresh timer too. */
    private void refresh() {
        DataStore.getInstance().findUserById(customer.getUserId())
                .filter(Customer.class::isInstance)
                .map(Customer.class::cast)
                .ifPresent(freshCustomer -> {
                    customer = freshCustomer;
                    AppSession.getInstance().refreshCurrentUser(freshCustomer);
                });

        Order selected = ordersTable.getSelectionModel().getSelectedItem();
        String selectedOrderId = selected == null ? null : selected.getOrderId();
        List<Order> latest = orderService.getCustomerOrders(customer);
        orders.setAll(latest);
        ordersTable.refresh();
        long active = latest.stream().filter(Order::isActive).count();
        orderCountLabel.setText(latest.size() + " order(s) • " + active + " in progress");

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
        if (freshSelected != null) {
            showDetails(freshSelected);
        } else if (!orders.isEmpty()) {
            ordersTable.getSelectionModel().selectFirst();
            showDetails(orders.get(0));
        } else {
            showDetails(null);
        }
    }

    private void showDetails(Order order) {
        boolean hasOrder = order != null;
        noSelectionLabel.setVisible(!hasOrder);
        noSelectionLabel.setManaged(!hasOrder);
        detailsBox.setVisible(hasOrder);
        detailsBox.setManaged(hasOrder);
        if (!hasOrder) {
            return;
        }

        detailOrderIdLabel.setText(order.getOrderId());
        StatusBadge.apply(detailStatusLabel, order.getStatus());
        buildProgress(order.getStatus());
        detailRestaurantLabel.setText(order.getRestaurant().getName() + "\n" + order.getRestaurant().getAddress());
        detailAddressLabel.setText(order.getDeliveryAddress());
        Driver driver = order.getDriver();
        detailDriverLabel.setText(driver == null
                ? "Not assigned yet"
                : driver.getUserName() + " • " + driver.getVehicleNumber() + " • " + driver.getPhone());
        detailPaymentLabel.setText(describePayment(order.getPayment()));
        detailItemsList.getItems().setAll(order.getItems().stream()
                .map(OrderTrackingController::describeItem)
                .collect(Collectors.toList()));
        detailDiscountLabel.setText("-" + FormatUtil.formatCurrency(order.getDiscount()));
        detailTotalLabel.setText(FormatUtil.formatCurrency(order.getTotalAmount()));
        showReviewSection(order);
    }

    private void showReviewSection(Order order) {
        Review review = order.getReview();
        boolean canReview = order.getStatus() == OrderStatus.DELIVERED && review == null;

        if (review != null) {
            reviewHintLabel.setText("You rated this order " + "★".repeat(review.getRating())
                    + (review.getComment().isEmpty() ? "" : "\n\"" + review.getComment() + "\""));
        } else if (order.getStatus() == OrderStatus.CANCELLED) {
            reviewHintLabel.setText("This order was cancelled.");
        } else if (!canReview) {
            reviewHintLabel.setText("You can leave a review once the order has been delivered.");
        } else {
            reviewHintLabel.setText("How was it? Choose 1 to 5 stars.");
        }

        reviewFormBox.setVisible(canReview);
        reviewFormBox.setManaged(canReview);
        // Do not wipe what the customer is typing when the auto-refresh re-renders the same order.
        if (!order.getOrderId().equals(reviewFormOrderId)) {
            reviewFormOrderId = order.getOrderId();
            reviewCommentArea.clear();
            setRating(0);
        }
    }

    private void buildProgress(OrderStatus status) {
        progressBox.getChildren().clear();
        if (status == OrderStatus.CANCELLED) {
            Label cancelled = new Label("Order cancelled by the restaurant");
            cancelled.getStyleClass().addAll("progress-step", "status-cancelled");
            progressBox.getChildren().add(cancelled);
            return;
        }
        int currentIndex = progressIndex(status);
        for (int i = 0; i < PROGRESS_STEPS.length; i++) {
            if (i > 0) {
                Label arrow = new Label("›");
                arrow.getStyleClass().add("progress-arrow");
                progressBox.getChildren().add(arrow);
            }
            Label step = new Label(i == 0 ? "Placed" : FormatUtil.formatStatus(PROGRESS_STEPS[i]));
            step.getStyleClass().add("progress-step");
            if (i < currentIndex) {
                step.getStyleClass().add("step-done");
            } else if (i == currentIndex) {
                step.getStyleClass().add("step-current");
            }
            progressBox.getChildren().add(step);
        }
    }

    /** Position of a status on the progress tracker; CONFIRMED counts as "Placed" and COOKED as "Preparing". */
    static int progressIndex(OrderStatus status) {
        if (status == OrderStatus.CONFIRMED) {
            return 0;
        }
        if (status == OrderStatus.COOKED) {
            return 1;
        }
        for (int i = 0; i < PROGRESS_STEPS.length; i++) {
            if (PROGRESS_STEPS[i] == status) {
                return i;
            }
        }
        return -1;
    }

    @FXML
    private void handleSubmitReview() {
        Order order = ordersTable.getSelectionModel().getSelectedItem();
        if (order == null) {
            AlertHelper.showWarning("No Order Selected", "Please select an order to review.");
            return;
        }
        String validationError = OrderService.validateReviewInput(selectedRating, reviewCommentArea.getText());
        if (validationError != null) {
            AlertHelper.showWarning("Invalid Review", validationError);
            return;
        }
        try {
            orderService.submitReview(order, selectedRating, reviewCommentArea.getText());
        } catch (IllegalStateException | IllegalArgumentException e) {
            AlertHelper.showError("Cannot Submit Review", e.getMessage());
            refresh();
            return;
        }
        AlertHelper.showSuccess("Thank You!", "Your review for " + order.getOrderId() + " has been submitted.");
        refresh();
    }

    @FXML
    private void handleRefresh() {
        DataStore.getInstance().reloadFromDatabase();
        refresh();
    }

    @FXML
    private void handleBackToMenu() {
        SceneManager.switchScene(SceneManager.CUSTOMER_MAIN_VIEW, MainApp.APP_TITLE + " - Customer");
    }

    @FXML
    private void handleLogout() {
        AppSession.getInstance().logout();
        SceneManager.switchScene(SceneManager.AUTH_VIEW, MainApp.APP_TITLE + " - Sign In");
    }

    static String describeItem(OrderItem item) {
        return item.getQuantity() + " × " + item.getMenuItem().getName()
                + "  —  " + FormatUtil.formatCurrency(item.getSubtotal());
    }

    static String describePayment(Payment payment) {
        if (payment == null) {
            return "Not paid (pay on delivery)";
        }
        return FormatUtil.formatStatus(payment.getStatus()) + " • " + FormatUtil.formatCurrency(payment.getAmount());
    }
}
