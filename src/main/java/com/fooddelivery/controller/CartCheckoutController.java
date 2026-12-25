package com.fooddelivery.controller;

import com.fooddelivery.MainApp;
import com.fooddelivery.exception.EmptyCartException;
import com.fooddelivery.exception.InvalidInputException;
import com.fooddelivery.exception.InvalidQuantityException;
import com.fooddelivery.exception.InvalidVoucherException;
import com.fooddelivery.exception.ItemNotFoundException;
import com.fooddelivery.model.order.Cart;
import com.fooddelivery.model.order.CartItem;
import com.fooddelivery.model.order.Order;
import com.fooddelivery.model.order.OrderStatus;
import com.fooddelivery.model.payment.ExternalPaymentGateway;
import com.fooddelivery.model.payment.IPaymentGateway;
import com.fooddelivery.model.payment.Voucher;
import com.fooddelivery.model.restaurant.Restaurant;
import com.fooddelivery.model.user.Customer;
import com.fooddelivery.model.user.User;
import com.fooddelivery.service.AppSession;
import com.fooddelivery.service.CartService;
import com.fooddelivery.service.OrderService;
import com.fooddelivery.util.AlertHelper;
import com.fooddelivery.util.FormatUtil;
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
    private final CartService cartService = new CartService();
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
    private TableColumn<CartItem, String> cartRestaurantColumn;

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

        voucherCodeField.textProperty().addListener((obs, oldVal, newVal) -> {
            String trimmed = newVal == null ? "" : newVal.trim();
            if (this.appliedVoucher != null && !this.appliedVoucher.getCode().equalsIgnoreCase(trimmed)) {
                this.appliedVoucher = null;
                removeVoucherButton.setVisible(false);
                removeVoucherButton.setManaged(false);
                hideVoucherStatus();
                refreshPriceSummary(AppSession.getInstance().getCurrentCart());
            } else if (this.appliedVoucher == null) {
                hideVoucherStatus();
            }
        });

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
        CartItem selectedItem = cartTableView.getSelectionModel().getSelectedItem();
        if (cart != null && !cart.isEmpty() && selectedItem == null) {
            AlertHelper.showWarning("No Item Selected", "Please select a cart item to update.");
            return;
        }

        try {
            String itemId = selectedItem != null ? selectedItem.getMenuItem().getItemId() : null;
            this.cartService.updateItemQuantity(cart, itemId, editQuantityField.getText());
            refreshCartView();
        } catch (EmptyCartException e) {
            AlertHelper.showError("Empty Cart", e.getMessage());
        } catch (InvalidQuantityException e) {
            AlertHelper.showError("Invalid Quantity", e.getMessage());
        } catch (ItemNotFoundException e) {
            AlertHelper.showError("Item Not Found", e.getMessage());
        }
    }

    @FXML
    private void handleRemoveItem() {
        Cart cart = AppSession.getInstance().getCurrentCart();
        CartItem selectedItem = cartTableView.getSelectionModel().getSelectedItem();
        if (cart != null && !cart.isEmpty() && selectedItem == null) {
            AlertHelper.showWarning("No Item Selected", "Please select a cart item to remove.");
            return;
        }

        try {
            String itemId = selectedItem != null ? selectedItem.getMenuItem().getItemId() : null;
            this.cartService.removeItem(cart, itemId);
            if (cart.isEmpty()) {
                AppSession.getInstance().setCurrentRestaurant(null);
                clearAppliedVoucherState();
            }
            refreshCartView();
        } catch (EmptyCartException e) {
            AlertHelper.showError("Empty Cart", e.getMessage());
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

        try {
            this.cartService.clearCart(cart);
        } catch (EmptyCartException e) {
            AlertHelper.showError("Empty Cart", e.getMessage());
            return;
        }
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

        Customer customer = AppSession.getInstance().getCurrentUser() instanceof Customer c ? c : null;
        try {
            Voucher voucher = this.orderService.validateVoucherForCustomer(customer, voucherCodeField.getText());
            this.appliedVoucher = voucher;
            voucherCodeField.setText(voucher.getCode());
            removeVoucherButton.setVisible(true);
            removeVoucherButton.setManaged(true);
            refreshPriceSummary(cart);

            List<Restaurant> storesInCart = this.cartService.findRestaurantsInCart(cart);
            double saved = this.orderService.calculateMultiStoreDiscount(cart, voucher);
            String note = storesInCart.size() > 1
                    ? "\nNote: With multiple stores, the voucher is applied to your highest-subtotal store order."
                    : "";
            AlertHelper.showSuccess(
                    "Voucher Applied",
                    "Voucher \"" + voucher.getCode() + "\" saves you "
                            + FormatUtil.formatCurrency(saved) + "." + note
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

        String effectiveAddress;
        try {
            effectiveAddress = this.orderService.resolveDeliveryAddress(customer, deliveryAddressField.getText());
        } catch (InvalidInputException e) {
            AlertHelper.showWarning("Delivery Address Required", e.getMessage());
            return;
        }

        String gatewayName = paymentGatewayComboBox.getValue();
        if (gatewayName == null || gatewayName.isBlank()) {
            AlertHelper.showWarning("Payment Gateway Required", "Please select a payment gateway.");
            return;
        }

        String voucherToUse = resolveVoucherCodeForCheckout();
        boolean isCod = GATEWAY_COD.equals(gatewayName);
        IPaymentGateway gateway = isCod ? null : new ExternalPaymentGateway(gatewayName);

        try {
            List<Order> orders = this.orderService.checkoutOrders(
                    customer,
                    session.getCurrentCart(),
                    effectiveAddress,
                    voucherToUse,
                    gateway
            );
            boolean checkoutSucceeded = isCod || orders.stream()
                    .allMatch(order -> order.getStatus() == OrderStatus.CONFIRMED);
            if (checkoutSucceeded) {
                session.setCurrentRestaurant(null);
                clearAppliedVoucherState();
                AlertHelper.showSuccess("Order Placed Successfully", buildConfirmationMessage(orders, gatewayName, isCod));
                SceneManager.switchScene(SceneManager.CUSTOMER_MAIN_VIEW, MainApp.APP_TITLE + " - Customer");
            } else {
                AlertHelper.showWarning("Payment Incomplete", buildConfirmationMessage(orders, gatewayName, false));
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

        cartRestaurantColumn.setCellValueFactory(cellData -> {
            Restaurant owner = this.cartService.findOwningRestaurant(cellData.getValue().getMenuItem().getItemId());
            return new ReadOnlyStringWrapper(owner != null ? owner.getName() : "Unknown");
        });
        cartItemNameColumn.setCellValueFactory(cellData ->
                new ReadOnlyStringWrapper(cellData.getValue().getMenuItem().getName()));
        cartUnitPriceColumn.setCellValueFactory(cellData ->
                new ReadOnlyStringWrapper(FormatUtil.formatCurrency(cellData.getValue().getMenuItem().getPrice())));
        cartQuantityColumn.setCellValueFactory(cellData ->
                new ReadOnlyStringWrapper(String.valueOf(cellData.getValue().getQuantity())));
        cartSubtotalColumn.setCellValueFactory(cellData ->
                new ReadOnlyStringWrapper(FormatUtil.formatCurrency(cellData.getValue().getSubtotal())));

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
        Cart cart = AppSession.getInstance().getCurrentCart();
        List<Restaurant> storesInCart = this.cartService.findRestaurantsInCart(cart);

        if (cart == null || cart.isEmpty()) {
            restaurantBannerLabel.setText("No items in cart");
            cartTableView.getItems().clear();
            itemCountLabel.setText("0 items in cart");
            selectedCartItemLabel.setText("Select an item to update");
            editQuantityField.clear();
            refreshPriceSummary(cart);
            return;
        }

        if (storesInCart.size() == 1) {
            restaurantBannerLabel.setText("Store: " + storesInCart.get(0).getName());
        } else if (storesInCart.size() > 1) {
            restaurantBannerLabel.setText(
                    "Ordering from " + storesInCart.size() + " stores (splits into " + storesInCart.size() + " orders)"
            );
        } else {
            restaurantBannerLabel.setText("No restaurant selected");
        }

        cartTableView.setItems(FXCollections.observableArrayList(cart.getItems()));
        int totalQty = CartService.getTotalQuantity(cart);
        itemCountLabel.setText(totalQty + (totalQty == 1 ? " item in cart" : " items in cart"));
        cartTableView.getSelectionModel().selectFirst();
        refreshPriceSummary(cart);
    }

    private void refreshPriceSummary(Cart cart) {
        double subtotal = cart == null ? 0.0 : cart.calculateTotal();
        double discount = this.orderService.calculateMultiStoreDiscount(cart, this.appliedVoucher);
        double total = this.orderService.calculateMultiStoreFinalTotal(cart, this.appliedVoucher);

        if (this.appliedVoucher != null) {
            showVoucherStatus(
                    "Applied " + this.appliedVoucher.getCode() + " (-" + FormatUtil.formatCurrency(discount) + ")",
                    false
            );
        }

        subtotalLabel.setText(FormatUtil.formatCurrency(subtotal));
        discountLabel.setText("-" + FormatUtil.formatCurrency(discount));
        totalLabel.setText(FormatUtil.formatCurrency(total));
    }

    private String resolveVoucherCodeForCheckout() {
        return this.appliedVoucher != null ? this.appliedVoucher.getCode() : null;
    }

    private void clearAppliedVoucherState() {
        this.appliedVoucher = null;
        voucherCodeField.clear();
        hideVoucherStatus();
        removeVoucherButton.setVisible(false);
        removeVoucherButton.setManaged(false);
    }

    private void hideVoucherStatus() {
        voucherStatusLabel.setText("");
        voucherStatusLabel.setVisible(false);
        voucherStatusLabel.setManaged(false);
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

    private static String buildConfirmationMessage(List<Order> orders, String gatewayName, boolean isCod) {
        String amountLabel = isCod ? "Amount Due (COD)" : "Total Paid";
        if (orders.size() == 1) {
            Order order = orders.get(0);
            return "Order ID: " + order.getOrderId()
                    + "\nRestaurant: " + order.getRestaurant().getName()
                    + "\nPayment Method: " + gatewayName
                    + "\n" + amountLabel + ": " + FormatUtil.formatCurrency(order.getTotalAmount())
                    + "\nStatus: " + order.getStatus();
        }
        StringBuilder builder = new StringBuilder();
        builder.append("Created ").append(orders.size()).append(" orders (1 per store):\n");
        double grandTotal = 0.0;
        for (Order order : orders) {
            grandTotal += order.getTotalAmount();
            builder.append("\n• ").append(order.getOrderId())
                    .append(" — ").append(order.getRestaurant().getName())
                    .append(": ").append(FormatUtil.formatCurrency(order.getTotalAmount()))
                    .append(" (").append(order.getStatus()).append(")");
        }
        builder.append("\n\nPayment Method: ").append(gatewayName)
                .append("\nCombined ").append(isCod ? "Amount Due (COD)" : "Total").append(": ")
                .append(FormatUtil.formatCurrency(grandTotal));
        return builder.toString();
    }
}
