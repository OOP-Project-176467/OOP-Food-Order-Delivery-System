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
import com.fooddelivery.model.restaurant.MenuItem;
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

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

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
            List<Restaurant> storesInCart = CustomerMainController.findRestaurantsInCart(
                    cart,
                    DataStore.getInstance().getRestaurants()
            );
            double saved = calculateMultiStoreDiscount(cart, DataStore.getInstance().getRestaurants(), voucher);
            String note = storesInCart.size() > 1
                    ? "\nNote: With multiple stores, the voucher is applied to your highest-subtotal store order."
                    : "";
            AlertHelper.showSuccess(
                    "Voucher Applied",
                    "Voucher \"" + voucher.getCode() + "\" saves you "
                            + CustomerMainController.formatCurrency(saved) + "." + note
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
            List<Order> orders = checkoutOrders(
                    this.orderService,
                    DataStore.getInstance(),
                    customer,
                    session.getCurrentCart(),
                    effectiveAddress,
                    voucherToUse,
                    gateway
            );
            session.setCurrentRestaurant(null);
            clearAppliedVoucherState();

            boolean allConfirmed = orders.stream()
                    .allMatch(order -> Order.STATUS_CONFIRMED.equals(order.getStatus()));
            if (allConfirmed) {
                AlertHelper.showSuccess("Order Placed Successfully", buildConfirmationMessage(orders, gatewayName));
                SceneManager.switchScene(SceneManager.CUSTOMER_MAIN_VIEW, MainApp.APP_TITLE + " - Customer");
            } else {
                AlertHelper.showWarning(
                        "Payment Incomplete",
                        buildConfirmationMessage(orders, gatewayName)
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

        cartRestaurantColumn.setCellValueFactory(cellData -> {
            Restaurant owner = findOwningRestaurant(
                    cellData.getValue().getMenuItem().getItemId(),
                    DataStore.getInstance().getRestaurants()
            );
            return new ReadOnlyStringWrapper(owner != null ? owner.getName() : "Unknown");
        });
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
        List<Restaurant> storesInCart = CustomerMainController.findRestaurantsInCart(
                cart,
                DataStore.getInstance().getRestaurants()
        );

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

        List<CartItem> items = cart.getItems();
        cartTableView.setItems(FXCollections.observableArrayList(items));
        int totalQty = CustomerMainController.getTotalCartQuantity(cart);
        itemCountLabel.setText(totalQty + (totalQty == 1 ? " item in cart" : " items in cart"));
        cartTableView.getSelectionModel().selectFirst();
        refreshPriceSummary(cart);
    }

    private void refreshPriceSummary(Cart cart) {
        double subtotal = cart == null ? 0.0 : cart.calculateTotal();
        List<Restaurant> allRestaurants = DataStore.getInstance().getRestaurants();
        double discount = calculateMultiStoreDiscount(cart, allRestaurants, this.appliedVoucher);
        double total = calculateMultiStoreFinalTotal(cart, allRestaurants, this.appliedVoucher);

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

    private static String buildConfirmationMessage(List<Order> orders, String gatewayName) {
        if (orders.size() == 1) {
            Order order = orders.get(0);
            return "Order ID: " + order.getOrderId()
                    + "\nRestaurant: " + order.getRestaurant().getName()
                    + "\nPayment Gateway: " + gatewayName
                    + "\nTotal Paid: " + CustomerMainController.formatCurrency(order.getTotalAmount())
                    + "\nStatus: " + order.getStatus();
        }
        StringBuilder builder = new StringBuilder();
        builder.append("Created ").append(orders.size()).append(" orders (1 per store):\n");
        double grandTotal = 0.0;
        for (Order order : orders) {
            grandTotal += order.getTotalAmount();
            builder.append("\n• ").append(order.getOrderId())
                    .append(" — ").append(order.getRestaurant().getName())
                    .append(": ").append(CustomerMainController.formatCurrency(order.getTotalAmount()))
                    .append(" (").append(order.getStatus()).append(")");
        }
        builder.append("\n\nPayment Gateway: ").append(gatewayName)
                .append("\nCombined Total: ").append(CustomerMainController.formatCurrency(grandTotal));
        return builder.toString();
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

    static double calculateMultiStoreDiscount(Cart cart, List<Restaurant> restaurants, Voucher voucher) {
        if (voucher == null || cart == null || cart.isEmpty()) {
            return 0.0;
        }
        try {
            Map<Restaurant, List<CartItem>> grouped = groupCartItemsByRestaurant(cart, restaurants);
            double maxGroupSubtotal = 0.0;
            for (List<CartItem> items : grouped.values()) {
                double groupSubtotal = items.stream().mapToDouble(CartItem::getSubtotal).sum();
                if (groupSubtotal > maxGroupSubtotal) {
                    maxGroupSubtotal = groupSubtotal;
                }
            }
            return Math.min(voucher.getDiscountAmount(), maxGroupSubtotal);
        } catch (ItemNotFoundException e) {
            return calculateDiscount(cart.calculateTotal(), voucher);
        }
    }

    static double calculateMultiStoreFinalTotal(Cart cart, List<Restaurant> restaurants, Voucher voucher) {
        if (cart == null || cart.isEmpty()) {
            return 0.0;
        }
        return Math.max(0.0, cart.calculateTotal() - calculateMultiStoreDiscount(cart, restaurants, voucher));
    }

    static Map<Restaurant, List<CartItem>> groupCartItemsByRestaurant(Cart cart, List<Restaurant> restaurants)
            throws ItemNotFoundException {
        Map<Restaurant, List<CartItem>> grouped = new LinkedHashMap<>();
        if (cart == null || cart.isEmpty()) {
            return grouped;
        }
        for (CartItem cartItem : cart.getItems()) {
            Restaurant owner = findOwningRestaurant(cartItem.getMenuItem().getItemId(), restaurants);
            if (owner == null) {
                throw new ItemNotFoundException(
                        "Restaurant for item \"" + cartItem.getMenuItem().getName() + "\" could not be found."
                );
            }
            grouped.computeIfAbsent(owner, key -> new ArrayList<>()).add(cartItem);
        }
        return grouped;
    }

    static Restaurant findOwningRestaurant(String itemId, List<Restaurant> restaurants) {
        if (itemId == null || restaurants == null) {
            return null;
        }
        for (Restaurant restaurant : restaurants) {
            try {
                restaurant.getMenu().findItem(itemId);
                return restaurant;
            } catch (ItemNotFoundException ignored) {
                // Continue searching other restaurants for the item's owner.
            }
        }
        return null;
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

    static List<Order> checkoutOrders(
            OrderService orderService,
            DataStore dataStore,
            Customer customer,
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

        Map<Restaurant, List<CartItem>> grouped = groupCartItemsByRestaurant(cart, dataStore.getRestaurants());

        // Atomic pre-validation across every store before creating any order.
        for (Map.Entry<Restaurant, List<CartItem>> entry : grouped.entrySet()) {
            Restaurant store = entry.getKey();
            for (CartItem item : entry.getValue()) {
                MenuItem menuItem = store.getMenu().findItem(item.getMenuItem().getItemId());
                if (!menuItem.isAvailable()) {
                    throw new ItemNotFoundException(menuItem.getName() + " is currently unavailable");
                }
            }
        }

        Voucher validatedVoucher = null;
        if (voucherCode != null && !voucherCode.trim().isEmpty()) {
            validatedVoucher = validateVoucher(dataStore, voucherCode);
        }

        Restaurant voucherTarget = null;
        if (validatedVoucher != null) {
            double maxSubtotal = -1.0;
            for (Map.Entry<Restaurant, List<CartItem>> entry : grouped.entrySet()) {
                double groupSubtotal = entry.getValue().stream().mapToDouble(CartItem::getSubtotal).sum();
                if (groupSubtotal > maxSubtotal) {
                    maxSubtotal = groupSubtotal;
                    voucherTarget = entry.getKey();
                }
            }
        }

        List<Order> createdOrders = new ArrayList<>();
        for (Map.Entry<Restaurant, List<CartItem>> entry : grouped.entrySet()) {
            Restaurant store = entry.getKey();
            Cart storeCart = new Cart();
            for (CartItem item : entry.getValue()) {
                try {
                    storeCart.addItem(item.getMenuItem(), item.getQuantity());
                } catch (InvalidQuantityException e) {
                    throw new IllegalStateException("Invalid quantity in cart for " + item.getMenuItem().getName(), e);
                }
            }
            Order order = orderService.placeOrder(customer, store, storeCart, deliveryAddress);
            if (validatedVoucher != null && store == voucherTarget) {
                orderService.applyVoucher(order, validatedVoucher.getCode());
            }
            orderService.payOrder(order, gateway);
            createdOrders.add(order);
        }

        cart.clear();
        return createdOrders;
    }
}
