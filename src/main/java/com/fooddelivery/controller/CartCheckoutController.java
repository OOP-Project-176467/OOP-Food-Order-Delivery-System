package com.fooddelivery.controller;

import com.fooddelivery.MainApp;
import com.fooddelivery.exception.EmptyCartException;
import com.fooddelivery.exception.InvalidQuantityException;
import com.fooddelivery.exception.InvalidVoucherException;
import com.fooddelivery.exception.ItemNotFoundException;
import com.fooddelivery.model.order.Cart;
import com.fooddelivery.model.order.CartItem;
import com.fooddelivery.model.order.Order;
import com.fooddelivery.model.payment.ExternalPaymentGateway;
import com.fooddelivery.model.payment.IPaymentGateway;
import com.fooddelivery.model.payment.Voucher;
import com.fooddelivery.model.restaurant.Restaurant;
import com.fooddelivery.model.user.Customer;
import com.fooddelivery.model.user.User;
import com.fooddelivery.service.AppSession;
import com.fooddelivery.service.DataStore;
import com.fooddelivery.service.OrderService;
import com.fooddelivery.util.AlertHelper;
import com.fooddelivery.util.SceneManager;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;

import java.util.List;

/**
 * Controller for CartCheckoutView.fxml handling cart adjustments, voucher application, and order checkout.
 */
public class CartCheckoutController {
    public static final String GATEWAY_VNPAY = "VNPay";
    public static final String GATEWAY_MOMO = "MoMo E-Wallet";
    public static final String GATEWAY_CARD = "Visa / MasterCard";
    public static final String GATEWAY_ZALOPAY = "ZaloPay";
    public static final String GATEWAY_COD = "Cash on Delivery (COD)";

    private final OrderService orderService = new OrderService();
    private Voucher appliedVoucher;

    @FXML
    private Button backToMenuButton;

    @FXML
    private Label restaurantBannerLabel;

    @FXML
    private Button trackOrdersButton;

    @FXML
    private Button logoutButton;

    @FXML
    private Label itemCountLabel;

    @FXML
    private Button clearCartButton;

    @FXML
    private TableView<CartItem> cartTableView;

    @FXML
    private TableColumn<CartItem, String> cartItemNameColumn;

    @FXML
    private TableColumn<CartItem, String> cartUnitPriceColumn;

    @FXML
    private TableColumn<CartItem, String> cartQuantityColumn;

    @FXML
    private TableColumn<CartItem, String> cartSubtotalColumn;

    @FXML
    private Label selectedCartItemLabel;

    @FXML
    private Button decreaseCartQtyButton;

    @FXML
    private TextField editQuantityField;

    @FXML
    private Button increaseCartQtyButton;

    @FXML
    private Button updateQuantityButton;

    @FXML
    private Button removeItemButton;

    @FXML
    private TextField deliveryAddressField;

    @FXML
    private TextField voucherCodeField;

    @FXML
    private Button applyVoucherButton;

    @FXML
    private Button removeVoucherButton;

    @FXML
    private Label voucherStatusLabel;

    @FXML
    private ComboBox<String> paymentGatewayComboBox;

    @FXML
    private Label subtotalLabel;

    @FXML
    private Label discountLabel;

    @FXML
    private Label totalLabel;

    @FXML
    private Button confirmOrderButton;

    @FXML
    public void initialize() {
        paymentGatewayComboBox.getItems().setAll(
                GATEWAY_VNPAY,
                GATEWAY_MOMO,
                GATEWAY_CARD,
                GATEWAY_ZALOPAY,
                GATEWAY_COD
        );
        paymentGatewayComboBox.setValue(GATEWAY_VNPAY);

        User currentUser = AppSession.getInstance().getCurrentUser();
        if (currentUser instanceof Customer customer && customer.getDeliveryAddress() != null) {
            deliveryAddressField.setText(customer.getDeliveryAddress());
        }

        setupCartTableView();
        refreshCartView();
    }

    @FXML
    private void handleDecreaseCartQuantity() {
        int current = readEditQuantityOrDefault(1);
        editQuantityField.setText(String.valueOf(Math.max(1, current - 1)));
    }

    @FXML
    private void handleIncreaseCartQuantity() {
        int current = readEditQuantityOrDefault(0);
        editQuantityField.setText(String.valueOf(Math.max(1, current + 1)));
    }

    @FXML
    private void handleUpdateQuantity() {
        Cart cart = AppSession.getInstance().getCurrentCart();
        if (cart == null || cart.isEmpty()) {
            AlertHelper.showError("Empty Cart", new EmptyCartException().getMessage());
            return;
        }

        CartItem selectedItem = cartTableView.getSelectionModel().getSelectedItem();
        if (selectedItem == null) {
            AlertHelper.showWarning("No Item Selected", "Please select a cart item to update.");
            return;
        }

        try {
            int newQuantity = CustomerMainController.parseQuantity(editQuantityField.getText());
            cart.updateQuantity(selectedItem.getMenuItem().getItemId(), newQuantity);
            refreshCartView();
        } catch (InvalidQuantityException e) {
            AlertHelper.showError("Invalid Quantity", e.getMessage());
        } catch (ItemNotFoundException e) {
            AlertHelper.showError("Item Not Found", e.getMessage());
        }
    }

    @FXML
    private void handleRemoveItem() {
        Cart cart = AppSession.getInstance().getCurrentCart();
        if (cart == null || cart.isEmpty()) {
            AlertHelper.showError("Empty Cart", new EmptyCartException().getMessage());
            return;
        }

        CartItem selectedItem = cartTableView.getSelectionModel().getSelectedItem();
        if (selectedItem == null) {
            AlertHelper.showWarning("No Item Selected", "Please select a cart item to remove.");
            return;
        }

        try {
            cart.removeItem(selectedItem.getMenuItem().getItemId());
            if (cart.isEmpty()) {
                AppSession.getInstance().setCurrentRestaurant(null);
                clearAppliedVoucherState();
            }
            refreshCartView();
        } catch (ItemNotFoundException e) {
            AlertHelper.showError("Item Not Found", e.getMessage());
        }
    }

    @FXML
    private void handleClearCart() {
        Cart cart = AppSession.getInstance().getCurrentCart();
        if (cart == null || cart.isEmpty()) {
            AlertHelper.showError("Empty Cart", new EmptyCartException().getMessage());
            return;
        }

        boolean confirmed = AlertHelper.showConfirmation("Clear Cart", "Remove all items from your cart?");
        if (!confirmed) {
            return;
        }

        cart.clear();
        AppSession.getInstance().setCurrentRestaurant(null);
        clearAppliedVoucherState();
        refreshCartView();
    }

    @FXML
    private void handleApplyVoucher() {
        Cart cart = AppSession.getInstance().getCurrentCart();
        if (cart == null || cart.isEmpty()) {
            AlertHelper.showError("Empty Cart", new EmptyCartException().getMessage());
            return;
        }

        try {
            Voucher voucher = validateVoucher(DataStore.getInstance(), voucherCodeField.getText());
            this.appliedVoucher = voucher;
            voucherCodeField.setText(voucher.getCode());
            showVoucherStatus(
                    "Applied " + voucher.getCode() + " (-" + CustomerMainController.formatCurrency(voucher.getDiscountAmount()) + ")",
                    false
            );
            removeVoucherButton.setVisible(true);
            removeVoucherButton.setManaged(true);
            refreshPriceSummary(cart);
            AlertHelper.showSuccess(
                    "Voucher Applied",
                    "Voucher \"" + voucher.getCode() + "\" saves you "
                            + CustomerMainController.formatCurrency(calculateDiscount(cart.calculateTotal(), voucher)) + "."
            );
        } catch (InvalidVoucherException e) {
            this.appliedVoucher = null;
            removeVoucherButton.setVisible(false);
            removeVoucherButton.setManaged(false);
            showVoucherStatus(e.getMessage(), true);
            refreshPriceSummary(cart);
            AlertHelper.showError("Invalid Voucher", e.getMessage());
        }
    }

    @FXML
    private void handleRemoveVoucher() {
        clearAppliedVoucherState();
        refreshPriceSummary(AppSession.getInstance().getCurrentCart());
    }

    @FXML
    private void handleConfirmOrder() {
        AppSession session = AppSession.getInstance();
        User currentUser = session.getCurrentUser();
        if (!(currentUser instanceof Customer customer)) {
            AlertHelper.showError("Session Error", "Please sign in as a customer to place an order.");
            return;
        }

        String rawAddress = deliveryAddressField.getText();
        String effectiveAddress = (rawAddress == null || rawAddress.isBlank())
                ? customer.getDeliveryAddress()
                : rawAddress.trim();
        if (effectiveAddress == null || effectiveAddress.isBlank()) {
            AlertHelper.showWarning("Delivery Address Required", "Please enter a delivery address.");
            return;
        }

        String gatewayName = paymentGatewayComboBox.getValue();
        if (gatewayName == null || gatewayName.isBlank()) {
            AlertHelper.showWarning("Payment Gateway Required", "Please select a payment gateway.");
            return;
        }

        String voucherToUse = resolveVoucherCodeForCheckout();
        IPaymentGateway gateway = new ExternalPaymentGateway(gatewayName);

        try {
            Order order = checkoutOrder(
                    this.orderService,
                    DataStore.getInstance(),
                    customer,
                    session.getCurrentRestaurant(),
                    session.getCurrentCart(),
                    effectiveAddress,
                    voucherToUse,
                    gateway
            );
            session.setCurrentRestaurant(null);
            clearAppliedVoucherState();

            if (Order.STATUS_CONFIRMED.equals(order.getStatus())) {
                AlertHelper.showSuccess("Order Placed Successfully", buildConfirmationMessage(order, gatewayName));
                SceneManager.switchScene(SceneManager.CUSTOMER_MAIN_VIEW, MainApp.APP_TITLE + " - Customer");
            } else {
                AlertHelper.showWarning(
                        "Payment Incomplete",
                        "Order " + order.getOrderId() + " was created with status " + order.getStatus()
                                + ", but payment via " + gatewayName + " did not complete."
                );
                refreshCartView();
            }
        } catch (EmptyCartException e) {
            AlertHelper.showError("Empty Cart", e.getMessage());
        } catch (InvalidVoucherException e) {
            showVoucherStatus(e.getMessage(), true);
            AlertHelper.showError("Invalid Voucher", e.getMessage());
        } catch (ItemNotFoundException e) {
            AlertHelper.showError("Item Unavailable", e.getMessage());
        } catch (IllegalArgumentException | IllegalStateException e) {
            AlertHelper.showError("Checkout Error", e.getMessage());
        }
    }

    @FXML
    private void handleBackToMenu() {
        SceneManager.switchScene(SceneManager.CUSTOMER_MAIN_VIEW, MainApp.APP_TITLE + " - Customer");
    }

    @FXML
    private void handleTrackOrders() {
        SceneManager.switchScene(SceneManager.ORDER_TRACKING_VIEW, MainApp.APP_TITLE + " - Track Orders");
    }

    @FXML
    private void handleLogout() {
        AppSession.getInstance().logout();
        SceneManager.switchScene(SceneManager.AUTH_VIEW, MainApp.APP_TITLE + " - Sign In");
    }

    private void setupCartTableView() {
        cartTableView.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        cartTableView.setPlaceholder(new Label("Your cart is empty. Return to the menu to add dishes."));

        cartItemNameColumn.setCellValueFactory(cellData ->
                new ReadOnlyStringWrapper(cellData.getValue().getMenuItem().getName()));
        cartUnitPriceColumn.setCellValueFactory(cellData ->
                new ReadOnlyStringWrapper(CustomerMainController.formatCurrency(cellData.getValue().getMenuItem().getPrice())));
        cartQuantityColumn.setCellValueFactory(cellData ->
                new ReadOnlyStringWrapper(String.valueOf(cellData.getValue().getQuantity())));
        cartSubtotalColumn.setCellValueFactory(cellData ->
                new ReadOnlyStringWrapper(CustomerMainController.formatCurrency(cellData.getValue().getSubtotal())));

        cartTableView.getSelectionModel().selectedItemProperty().addListener((obs, oldItem, newItem) -> {
            if (newItem == null) {
                selectedCartItemLabel.setText("Select an item to update");
                editQuantityField.clear();
            } else {
                selectedCartItemLabel.setText(newItem.getMenuItem().getName());
                editQuantityField.setText(String.valueOf(newItem.getQuantity()));
            }
        });
    }

    private void refreshCartView() {
        AppSession session = AppSession.getInstance();
        Cart cart = session.getCurrentCart();
        Restaurant restaurant = resolveCartRestaurant(
                cart,
                session.getCurrentRestaurant(),
                DataStore.getInstance().getRestaurants()
        );
        if (restaurant != null && session.getCurrentRestaurant() == null) {
            session.setCurrentRestaurant(restaurant);
        }

        restaurantBannerLabel.setText(restaurant != null
                ? "Restaurant: " + restaurant.getName()
                : "No restaurant selected");

        if (cart == null || cart.isEmpty()) {
            cartTableView.getItems().clear();
            itemCountLabel.setText("0 items in cart");
            selectedCartItemLabel.setText("Select an item to update");
            editQuantityField.clear();
            refreshPriceSummary(cart);
            return;
        }

        List<CartItem> items = cart.getItems();
        cartTableView.setItems(FXCollections.observableArrayList(items));
        int totalQty = CustomerMainController.getTotalCartQuantity(cart);
        itemCountLabel.setText(totalQty + (totalQty == 1 ? " item in cart" : " items in cart"));
        cartTableView.getSelectionModel().selectFirst();
        refreshPriceSummary(cart);
    }

    private void refreshPriceSummary(Cart cart) {
        double subtotal = cart == null ? 0.0 : cart.calculateTotal();
        double discount = calculateDiscount(subtotal, this.appliedVoucher);
        double total = calculateFinalTotal(subtotal, this.appliedVoucher);

        subtotalLabel.setText(CustomerMainController.formatCurrency(subtotal));
        discountLabel.setText("-" + CustomerMainController.formatCurrency(discount));
        totalLabel.setText(CustomerMainController.formatCurrency(total));
    }

    private String resolveVoucherCodeForCheckout() {
        String typed = voucherCodeField.getText();
        if (typed != null && !typed.trim().isEmpty()) {
            return typed.trim();
        }
        return this.appliedVoucher != null ? this.appliedVoucher.getCode() : null;
    }

    private void clearAppliedVoucherState() {
        this.appliedVoucher = null;
        voucherCodeField.clear();
        voucherStatusLabel.setText("");
        voucherStatusLabel.setVisible(false);
        voucherStatusLabel.setManaged(false);
        removeVoucherButton.setVisible(false);
        removeVoucherButton.setManaged(false);
    }

    private void showVoucherStatus(String message, boolean isError) {
        voucherStatusLabel.getStyleClass().removeAll("error-label", "success-label");
        voucherStatusLabel.getStyleClass().add(isError ? "error-label" : "success-label");
        voucherStatusLabel.setText(message);
        voucherStatusLabel.setVisible(true);
        voucherStatusLabel.setManaged(true);
    }

    private int readEditQuantityOrDefault(int fallback) {
        String text = editQuantityField.getText();
        if (text == null || text.trim().isEmpty()) {
            return fallback;
        }
        try {
            return Integer.parseInt(text.trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private static String buildConfirmationMessage(Order order, String gatewayName) {
        return "Order ID: " + order.getOrderId()
                + "\nRestaurant: " + order.getRestaurant().getName()
                + "\nPayment Gateway: " + gatewayName
                + "\nTotal Paid: " + CustomerMainController.formatCurrency(order.getTotalAmount())
                + "\nStatus: " + order.getStatus();
    }

    static Voucher validateVoucher(DataStore dataStore, String rawCode) throws InvalidVoucherException {
        if (dataStore == null) {
            throw new IllegalArgumentException("DataStore must not be null.");
        }
        if (rawCode == null || rawCode.trim().isEmpty()) {
            throw new InvalidVoucherException("Please enter a voucher code.");
        }
        String code = rawCode.trim();
        Voucher voucher = dataStore.findVoucherByCode(code)
                .orElseThrow(() -> new InvalidVoucherException("Voucher \"" + code + "\" does not exist."));
        if (!voucher.isValid()) {
            throw new InvalidVoucherException("Voucher \"" + voucher.getCode() + "\" is invalid or expired.");
        }
        return voucher;
    }

    static double calculateDiscount(double subtotal, Voucher voucher) {
        if (voucher == null || subtotal <= 0) {
            return 0.0;
        }
        return Math.min(voucher.getDiscountAmount(), subtotal);
    }

    static double calculateFinalTotal(double subtotal, Voucher voucher) {
        return Math.max(0.0, subtotal - calculateDiscount(subtotal, voucher));
    }

    static Restaurant resolveCartRestaurant(Cart cart, Restaurant sessionRestaurant, List<Restaurant> restaurants) {
        if (cart == null || cart.isEmpty()) {
            return sessionRestaurant;
        }
        if (sessionRestaurant != null) {
            return sessionRestaurant;
        }
        if (restaurants == null) {
            return null;
        }
        String firstItemId = cart.getItems().get(0).getMenuItem().getItemId();
        for (Restaurant restaurant : restaurants) {
            try {
                restaurant.getMenu().findItem(firstItemId);
                return restaurant;
            } catch (ItemNotFoundException ignored) {
                // Continue searching other restaurants for the cart item's owner.
            }
        }
        return null;
    }

    static Order checkoutOrder(
            OrderService orderService,
            DataStore dataStore,
            Customer customer,
            Restaurant restaurant,
            Cart cart,
            String deliveryAddress,
            String voucherCode,
            IPaymentGateway gateway
    ) throws EmptyCartException, ItemNotFoundException, InvalidVoucherException {
        if (orderService == null || dataStore == null || customer == null) {
            throw new IllegalArgumentException("OrderService, DataStore, and Customer must not be null.");
        }
        if (cart == null || cart.isEmpty()) {
            throw new EmptyCartException();
        }

        Restaurant targetRestaurant = resolveCartRestaurant(cart, restaurant, dataStore.getRestaurants());
        if (targetRestaurant == null) {
            throw new ItemNotFoundException("Restaurant for cart items could not be found.");
        }

        Voucher validatedVoucher = null;
        if (voucherCode != null && !voucherCode.trim().isEmpty()) {
            validatedVoucher = validateVoucher(dataStore, voucherCode);
        }

        Order order = orderService.placeOrder(customer, targetRestaurant, cart, deliveryAddress);
        if (validatedVoucher != null) {
            orderService.applyVoucher(order, validatedVoucher.getCode());
        }
        orderService.payOrder(order, gateway);
        return order;
    }
}
