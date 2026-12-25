package com.fooddelivery.service;

import com.fooddelivery.exception.EmptyCartException;
import com.fooddelivery.exception.InvalidInputException;
import com.fooddelivery.exception.InvalidOperationException;
import com.fooddelivery.exception.InvalidQuantityException;
import com.fooddelivery.exception.InvalidVoucherException;
import com.fooddelivery.exception.ItemNotFoundException;
import com.fooddelivery.model.order.Cart;
import com.fooddelivery.model.order.CartItem;
import com.fooddelivery.model.order.Order;
import com.fooddelivery.model.order.OrderItem;
import com.fooddelivery.model.payment.CashOnDeliveryGateway;
import com.fooddelivery.model.payment.IPaymentGateway;
import com.fooddelivery.model.payment.Payment;
import com.fooddelivery.model.payment.Review;
import com.fooddelivery.model.payment.Voucher;
import com.fooddelivery.model.restaurant.MenuItem;
import com.fooddelivery.model.restaurant.Restaurant;
import com.fooddelivery.model.user.Customer;
import com.fooddelivery.model.user.Driver;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

public class OrderService {
    public static final int MAX_REVIEW_COMMENT_LENGTH = 500;
    public static final String FILTER_ACTIVE = "In progress";
    public static final String FILTER_ALL = "All orders";
    public static final String FILTER_NEW = "New";
    public static final String FILTER_PREPARING = "Preparing";
    public static final String FILTER_DONE = "Completed / cancelled";

    private final DataStore dataStore;

    public OrderService() {
        this(DataStore.getInstance());
    }

    public OrderService(DataStore dataStore) {
        if (dataStore == null) {
            throw new IllegalArgumentException("DataStore must not be null");
        }
        this.dataStore = dataStore;
    }

    public Order placeOrder(Customer customer, Restaurant restaurant, Cart cart, String deliveryAddress)
            throws EmptyCartException, ItemNotFoundException {
        if (customer == null || restaurant == null || cart == null) {
            throw new IllegalArgumentException("Customer, restaurant and cart must not be null");
        }
        if (cart.isEmpty()) {
            throw new EmptyCartException();
        }

        List<OrderItem> orderItems = new ArrayList<>();
        for (CartItem cartItem : cart.getItems()) {
            MenuItem menuItem = restaurant.getMenu().findItem(cartItem.getMenuItem().getItemId());
            if (!menuItem.isAvailable()) {
                throw new ItemNotFoundException(menuItem.getName() + " is currently unavailable");
            }
            orderItems.add(OrderItem.fromCartItem(cartItem));
        }

        String address = (deliveryAddress == null || deliveryAddress.isBlank())
                ? customer.getDeliveryAddress()
                : deliveryAddress;
        Order order = new Order(customer, restaurant, address, orderItems);
        this.dataStore.saveOrder(order);
        cart.clear();
        return order;
    }

    public Voucher validateVoucher(String rawCode) throws InvalidVoucherException {
        if (rawCode == null || rawCode.trim().isEmpty()) {
            throw new InvalidVoucherException("Please enter a voucher code.");
        }
        String code = rawCode.trim();
        Voucher voucher = this.dataStore.findVoucherByCode(code)
                .orElseThrow(() -> new InvalidVoucherException("Voucher \"" + code + "\" does not exist."));
        if (!voucher.isValid()) {
            throw new InvalidVoucherException("Voucher \"" + voucher.getCode() + "\" is invalid or expired.");
        }
        return voucher;
    }

    public static double calculateDiscount(double subtotal, Voucher voucher) {
        if (voucher == null || subtotal <= 0) {
            return 0.0;
        }
        return Math.min(voucher.getDiscountAmount(), subtotal);
    }

    public static double calculateFinalTotal(double subtotal, Voucher voucher) {
        return Math.max(0.0, subtotal - calculateDiscount(subtotal, voucher));
    }

    public double calculateMultiStoreDiscount(Cart cart, Voucher voucher) {
        return calculateMultiStoreDiscount(cart, this.dataStore.getRestaurants(), voucher);
    }

    public static double calculateMultiStoreDiscount(Cart cart, List<Restaurant> restaurants, Voucher voucher) {
        if (voucher == null || cart == null || cart.isEmpty()) {
            return 0.0;
        }
        try {
            Map<Restaurant, List<CartItem>> grouped = CartService.groupItemsByRestaurant(cart, restaurants);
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

    public double calculateMultiStoreFinalTotal(Cart cart, Voucher voucher) {
        return calculateMultiStoreFinalTotal(cart, this.dataStore.getRestaurants(), voucher);
    }

    public static double calculateMultiStoreFinalTotal(Cart cart, List<Restaurant> restaurants, Voucher voucher) {
        if (cart == null || cart.isEmpty()) {
            return 0.0;
        }
        return Math.max(0.0, cart.calculateTotal() - calculateMultiStoreDiscount(cart, restaurants, voucher));
    }

    public String resolveDeliveryAddress(Customer customer, String rawAddress) throws InvalidInputException {
        if (customer == null) {
            throw new IllegalArgumentException("Customer must not be null");
        }
        String effectiveAddress = (rawAddress == null || rawAddress.isBlank())
                ? customer.getDeliveryAddress()
                : rawAddress.trim();
        if (effectiveAddress == null || effectiveAddress.isBlank()) {
            throw new InvalidInputException("Please enter a delivery address.");
        }
        return effectiveAddress;
    }

    public Order checkoutOrder(
            Customer customer,
            Restaurant restaurant,
            Cart cart,
            String deliveryAddress,
            String voucherCode,
            IPaymentGateway gateway
    ) throws EmptyCartException, ItemNotFoundException, InvalidVoucherException {
        if (customer == null) {
            throw new IllegalArgumentException("Customer must not be null.");
        }
        if (cart == null || cart.isEmpty()) {
            throw new EmptyCartException();
        }

        Restaurant targetRestaurant = CartService.resolveCartRestaurant(cart, restaurant, this.dataStore.getRestaurants());
        if (targetRestaurant == null) {
            throw new ItemNotFoundException("Restaurant for cart items could not be found.");
        }

        Voucher validatedVoucher = null;
        if (voucherCode != null && !voucherCode.trim().isEmpty()) {
            validatedVoucher = validateVoucher(voucherCode);
        }

        Order order = placeOrder(customer, targetRestaurant, cart, deliveryAddress);
        if (validatedVoucher != null) {
            applyVoucher(order, validatedVoucher.getCode());
        }
        payOrder(order, gateway);
        return order;
    }

    public List<Order> checkoutOrders(
            Customer customer,
            Cart cart,
            String deliveryAddress,
            String voucherCode,
            IPaymentGateway gateway
    ) throws EmptyCartException, ItemNotFoundException, InvalidVoucherException {
        if (customer == null) {
            throw new IllegalArgumentException("Customer must not be null.");
        }
        if (cart == null || cart.isEmpty()) {
            throw new EmptyCartException();
        }

        Map<Restaurant, List<CartItem>> grouped = CartService.groupItemsByRestaurant(cart, this.dataStore.getRestaurants());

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
            validatedVoucher = validateVoucher(voucherCode);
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
            Order order = placeOrder(customer, store, storeCart, deliveryAddress);
            if (validatedVoucher != null && store == voucherTarget) {
                applyVoucher(order, validatedVoucher.getCode());
            }
            payOrder(order, gateway);
            createdOrders.add(order);
        }

        cart.clear();
        return createdOrders;
    }

    public double applyVoucher(Order order, String voucherCode) throws InvalidVoucherException {
        requireOrder(order);
        Voucher voucher = this.dataStore.findVoucherByCode(voucherCode)
                .orElseThrow(() -> new InvalidVoucherException("Voucher " + voucherCode + " does not exist"));
        double updatedTotal = order.applyVoucher(voucher);
        this.dataStore.updateOrder(order);
        return updatedTotal;
    }

    /**
     * Pays a new order. Online payments are charged immediately; cash on delivery confirms the order
     * but keeps the payment PENDING until {@link #completeDelivery(Driver, Order)}.
     */
    public boolean payOrder(Order order, IPaymentGateway gateway) {
        requireOrder(order);
        if (!Order.STATUS_PENDING.equals(order.getStatus())) {
            throw new IllegalStateException("Only pending orders can be paid");
        }
        Payment payment = new Payment(order.getTotalAmount());
        order.setPayment(payment);
        boolean payLater = gateway != null && gateway.isPaidOnDelivery();
        boolean success = payLater || payment.makePayment(gateway);
        if (success) {
            order.updateStatus(Order.STATUS_CONFIRMED);
        }
        this.dataStore.updateOrder(order);
        return success;
    }

    public void updateOrderStatus(Order order, String newStatus) {
        requireOrder(order);
        order.updateStatus(newStatus);
        if (Order.STATUS_CANCELLED.equals(newStatus)) {
            refundIfPaid(order);
        }
        this.dataStore.updateOrder(order);
    }

    public static String validateReviewInput(int rating, String comment) {
        if (rating < 1 || rating > 5) {
            return "Please choose a rating from 1 to 5 stars.";
        }
        if (comment != null && comment.trim().length() > MAX_REVIEW_COMMENT_LENGTH) {
            return "Comment must be at most " + MAX_REVIEW_COMMENT_LENGTH + " characters.";
        }
        return null;
    }

    public Review submitReview(Order order, int rating, String comment) {
        requireOrder(order);
        if (!Order.STATUS_DELIVERED.equals(order.getStatus())) {
            throw new IllegalStateException("Only delivered orders can be reviewed");
        }
        if (order.getReview() != null) {
            throw new IllegalStateException("This order has already been reviewed");
        }
        String validationError = validateReviewInput(rating, comment);
        if (validationError != null) {
            throw new IllegalArgumentException(validationError);
        }
        Review review = new Review(rating, comment);
        order.setReview(review);

        List<Order> reviewedOrders = this.dataStore.findReviewedOrdersByRestaurant(
                order.getRestaurant().getRestaurantId()
        );
        if (!reviewedOrders.isEmpty()) {
            double avg = reviewedOrders.stream()
                    .mapToInt(o -> o.getReview().getRating())
                    .average()
                    .orElse(order.getRestaurant().getRating());
            float rounded = Math.round(avg * 10f) / 10f;
            order.getRestaurant().setRating(rounded);
            this.dataStore.saveRestaurant(order.getRestaurant());
        }
        this.dataStore.updateOrder(order);
        return review;
    }

    // ---------------------------------------------------------------- Queries & filtering

    public List<Order> getCustomerOrders(Customer customer) {
        return this.dataStore.findOrdersByCustomer(customer).stream()
                .sorted(Comparator.comparing(Order::getOrderDate).reversed())
                .collect(Collectors.toList());
    }

    public List<Order> getRestaurantOrders(Restaurant restaurant, String filter) {
        if (restaurant == null) {
            return List.of();
        }
        return this.dataStore.findOrdersByRestaurant(restaurant).stream()
                .filter(order -> matchesFilter(order, filter))
                .sorted(Comparator.comparing(Order::getOrderDate).reversed())
                .collect(Collectors.toList());
    }

    public long countNewOrders(Restaurant restaurant) {
        if (restaurant == null) {
            return 0;
        }
        return this.dataStore.findOrdersByRestaurant(restaurant).stream()
                .filter(OrderService::isNewOrder)
                .count();
    }

    public List<Order> getWaitingOrdersForDriver() {
        return this.dataStore.findOrdersWaitingForDriver();
    }

    public List<Order> getDriverHistory(Driver driver) {
        requireDriver(driver);
        return this.dataStore.findOrdersByDriver(driver).stream()
                .sorted(Comparator.comparing(Order::getOrderDate).reversed())
                .collect(Collectors.toList());
    }

    public static boolean isNewOrder(Order order) {
        return order != null
                && (Order.STATUS_PENDING.equals(order.getStatus()) || Order.STATUS_CONFIRMED.equals(order.getStatus()));
    }

    public static boolean matchesFilter(Order order, String filter) {
        if (order == null) {
            return false;
        }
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

    // ---------------------------------------------------------------- Restaurant staff workflow

    /** Restaurant accepts a new order and starts cooking (PENDING/CONFIRMED -> PREPARING). */
    public void acceptOrder(Order order) throws InvalidOperationException {
        requireOrder(order);
        if (!Order.STATUS_PENDING.equals(order.getStatus()) && !Order.STATUS_CONFIRMED.equals(order.getStatus())) {
            throw new InvalidOperationException("Only new orders can be accepted (current status: "
                    + order.getStatus() + ")");
        }
        order.updateStatus(Order.STATUS_PREPARING);
        this.dataStore.updateOrder(order);
    }

    /** Food is cooked and waits for a driver (PREPARING -> READY). */
    public void markOrderReady(Order order) throws InvalidOperationException {
        requireOrder(order);
        if (!Order.STATUS_PREPARING.equals(order.getStatus())) {
            throw new InvalidOperationException("Only orders being prepared can be marked as ready (current status: "
                    + order.getStatus() + ")");
        }
        order.updateStatus(Order.STATUS_READY);
        this.dataStore.updateOrder(order);
    }

    /** Restaurant rejects an order that has not been started yet (PENDING/CONFIRMED -> CANCELLED) and refunds it if paid. */
    public void rejectOrder(Order order) throws InvalidOperationException {
        requireOrder(order);
        if (!Order.STATUS_PENDING.equals(order.getStatus()) && !Order.STATUS_CONFIRMED.equals(order.getStatus())) {
            throw new InvalidOperationException("Only new orders can be rejected (current status: "
                    + order.getStatus() + ")");
        }
        order.updateStatus(Order.STATUS_CANCELLED);
        refundIfPaid(order);
        this.dataStore.updateOrder(order);
    }

    // ---------------------------------------------------------------- Driver workflow

    public void setDriverAvailability(Driver driver, boolean available) throws InvalidOperationException {
        requireDriver(driver);
        if (available && getCurrentDelivery(driver) != null) {
            throw new InvalidOperationException("Finish your current delivery before taking new orders");
        }
        driver.setAvailable(available);
        this.dataStore.updateUser(driver);
    }

    public Order getCurrentDelivery(Driver driver) {
        requireDriver(driver);
        return this.dataStore.findOrdersByDriver(driver).stream()
                .filter(order -> Order.STATUS_DELIVERING.equals(order.getStatus()))
                .findFirst()
                .orElse(null);
    }

    /** Driver picks up a ready order (READY -> DELIVERING). The driver is busy until the delivery is completed. */
    public void deliverOrder(Driver driver, Order order) throws InvalidOperationException {
        requireDriver(driver);
        requireOrder(order);
        if (!driver.getAvailable()) {
            throw new InvalidOperationException("Turn on \"Available\" before accepting an order");
        }
        if (getCurrentDelivery(driver) != null) {
            throw new InvalidOperationException("You are already delivering another order");
        }
        if (!Order.STATUS_READY.equals(order.getStatus())) {
            throw new InvalidOperationException("Order " + order.getOrderId() + " is not ready for pickup (current status: "
                    + order.getStatus() + ")");
        }
        if (order.getDriver() != null) {
            throw new InvalidOperationException("Order " + order.getOrderId() + " has already been taken by another driver");
        }
        order.setDriver(driver);
        order.updateStatus(Order.STATUS_DELIVERING);
        driver.setAvailable(false);
        this.dataStore.updateOrder(order);
        this.dataStore.updateUser(driver);
    }

    /** Driver hands the food to the customer (DELIVERING -> DELIVERED) and collects the cash if it is still due. */
    public void completeDelivery(Driver driver, Order order) throws InvalidOperationException {
        requireDriver(driver);
        requireOrder(order);
        if (order.getDriver() != driver) {
            throw new InvalidOperationException("Order " + order.getOrderId() + " is not assigned to you");
        }
        if (!Order.STATUS_DELIVERING.equals(order.getStatus())) {
            throw new InvalidOperationException("Order " + order.getOrderId() + " is not being delivered (current status: "
                    + order.getStatus() + ")");
        }
        order.updateStatus(Order.STATUS_DELIVERED);
        Payment payment = order.getPayment();
        if (payment != null && Payment.STATUS_PENDING.equals(payment.getStatus())) {
            payment.makePayment(new CashOnDeliveryGateway());
        }
        driver.setAvailable(true);
        this.dataStore.updateOrder(order);
        this.dataStore.updateUser(driver);
    }

    private void refundIfPaid(Order order) {
        Payment payment = order.getPayment();
        if (payment != null && Payment.STATUS_COMPLETED.equals(payment.getStatus())) {
            payment.refund();
        }
    }

    private void requireDriver(Driver driver) {
        if (driver == null) {
            throw new IllegalArgumentException("Driver must not be null");
        }
    }

    private void requireOrder(Order order) {
        if (order == null) {
            throw new IllegalArgumentException("Order must not be null");
        }
    }
}
