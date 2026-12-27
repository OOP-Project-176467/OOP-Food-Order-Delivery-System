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
import com.fooddelivery.model.order.OrderStatus;
import com.fooddelivery.model.payment.IPaymentGateway;
import com.fooddelivery.model.payment.Payment;
import com.fooddelivery.model.payment.Review;
import com.fooddelivery.model.payment.Voucher;
import com.fooddelivery.model.restaurant.MenuItem;
import com.fooddelivery.model.restaurant.Restaurant;
import com.fooddelivery.model.user.Customer;
import com.fooddelivery.model.user.Driver;
import com.fooddelivery.model.user.RestaurantStaff;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

public class OrderService {
    public static final int MAX_REVIEW_COMMENT_LENGTH = 500;
    public static final int MAX_ACTIVE_DELIVERIES = 5;
    public static final String FILTER_ACTIVE = "In progress";
    public static final String FILTER_ALL = "All orders";
    public static final String FILTER_NEW = "New";
    public static final String FILTER_PREPARING = "Preparing";
    public static final String FILTER_COOKED = "Cooked (Notify Driver)";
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

        this.dataStore.syncFromDatabase();
        Customer currentCustomer = resolveCustomer(customer);
        Restaurant currentRestaurant = resolveRestaurant(restaurant);

        List<OrderItem> orderItems = new ArrayList<>();
        for (CartItem cartItem : cart.getItems()) {
            MenuItem menuItem = currentRestaurant.getMenu().findItem(cartItem.getMenuItem().getItemId());
            if (!menuItem.isAvailable()) {
                throw new ItemNotFoundException(menuItem.getName() + " is currently unavailable");
            }
            orderItems.add(OrderItem.fromCartItem(cartItem));
        }

        String address = (deliveryAddress == null || deliveryAddress.isBlank())
                ? currentCustomer.getDeliveryAddress()
                : deliveryAddress;
        Order order = new Order(currentCustomer, currentRestaurant, address, orderItems);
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

    public Voucher validateVoucherForCustomer(Customer customer, String rawCode) throws InvalidVoucherException {
        Voucher voucher = validateVoucher(rawCode);
        if (customer != null && this.dataStore.hasCustomerUsedVoucher(customer, voucher.getCode())) {
            throw new InvalidVoucherException(
                    "You have already used voucher \"" + voucher.getCode() + "\"."
            );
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
            validatedVoucher = validateVoucherForCustomer(customer, voucherCode);
        }

        Order order = placeOrder(customer, targetRestaurant, cart, deliveryAddress);
        if (validatedVoucher != null) {
            applyVoucher(order, validatedVoucher.getCode());
        }
        if (gateway != null) {
            payOrder(order, gateway);
        }
        return order;
    }

    /**
     * Splits a cart into one order per restaurant and processes payment.
     * Pass {@code gateway == null} for Cash on Delivery (orders remain {@link OrderStatus#PENDING}
     * with no online payment record so drivers know to collect cash).
     */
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
            validatedVoucher = validateVoucherForCustomer(customer, voucherCode);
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
        boolean allOnlinePaymentsSucceeded = true;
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
            if (validatedVoucher != null && Objects.equals(store, voucherTarget)) {
                applyVoucher(order, validatedVoucher.getCode());
            }
            if (gateway != null && !payOrder(order, gateway)) {
                allOnlinePaymentsSucceeded = false;
            }
            createdOrders.add(this.dataStore.findOrderById(order.getOrderId()).orElse(order));
        }

        if (gateway == null || allOnlinePaymentsSucceeded) {
            cart.clear();
        }
        return createdOrders;
    }

    public double applyVoucher(Order order, String voucherCode) throws InvalidVoucherException {
        requireOrder(order);
        this.dataStore.syncFromDatabase();
        Order currentOrder = resolveOrder(order);
        Voucher voucher = this.dataStore.findVoucherByCode(voucherCode)
                .orElseThrow(() -> new InvalidVoucherException("Voucher " + voucherCode + " does not exist"));
        if (this.dataStore.hasCustomerUsedVoucher(currentOrder.getCustomer(), voucher.getCode(), currentOrder.getOrderId())) {
            throw new InvalidVoucherException(
                    "You have already used voucher \"" + voucher.getCode() + "\"."
            );
        }
        double updatedTotal = currentOrder.applyVoucher(voucher);
        this.dataStore.updateOrder(currentOrder);
        return updatedTotal;
    }

    public boolean payOrder(Order order, IPaymentGateway gateway) {
        requireOrder(order);
        this.dataStore.syncFromDatabase();
        Order currentOrder = resolveOrder(order);
        if (currentOrder.getStatus() != OrderStatus.PENDING) {
            throw new IllegalStateException("Only pending orders can be paid");
        }
        Payment payment = new Payment(currentOrder.getTotalAmount());
        currentOrder.setPayment(payment);
        boolean success = payment.makePayment(gateway);
        if (success) {
            currentOrder.updateStatus(OrderStatus.CONFIRMED);
        }
        this.dataStore.updateOrder(currentOrder);
        return success;
    }

    public void updateOrderStatus(Order order, OrderStatus newStatus) {
        requireOrder(order);
        this.dataStore.syncFromDatabase();
        Order currentOrder = resolveOrder(order);
        currentOrder.updateStatus(newStatus);
        this.dataStore.updateOrder(currentOrder);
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
        this.dataStore.syncFromDatabase();
        Order currentOrder = resolveOrder(order);
        if (currentOrder.getStatus() != OrderStatus.DELIVERED) {
            throw new IllegalStateException("Only delivered orders can be reviewed");
        }
        if (currentOrder.getReview() != null) {
            throw new IllegalStateException("This order has already been reviewed");
        }
        String validationError = validateReviewInput(rating, comment);
        if (validationError != null) {
            throw new IllegalArgumentException(validationError);
        }
        Review review = new Review(rating, comment);
        currentOrder.setReview(review);

        List<Order> reviewedOrders = this.dataStore.findReviewedOrdersByRestaurant(
                currentOrder.getRestaurant().getRestaurantId()
        );
        if (!reviewedOrders.isEmpty()) {
            double avg = reviewedOrders.stream()
                    .mapToInt(o -> o.getReview().getRating())
                    .average()
                    .orElse(currentOrder.getRestaurant().getRating());
            float rounded = Math.round(avg * 10f) / 10f;
            currentOrder.getRestaurant().setRating(rounded);
            this.dataStore.saveRestaurant(currentOrder.getRestaurant());
        }
        this.dataStore.updateOrder(currentOrder);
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

    /**
     * Returns orders visible to a specific restaurant staff member.
     * Chefs only receive cooking requests already recorded by Staff (excluding unrecorded PENDING/CONFIRMED orders).
     */
    public List<Order> getRestaurantOrdersForStaff(RestaurantStaff actor, Restaurant restaurant, String filter) {
        if (actor == null || restaurant == null) {
            return List.of();
        }
        boolean kitchenOnly = actor.canMarkCookingDone() && !actor.canAcceptOrRejectOrder();
        return this.dataStore.findOrdersByRestaurant(restaurant).stream()
                .filter(order -> !kitchenOnly || order.getStatus().isKitchenVisible())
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

    public long countPreparingOrders(Restaurant restaurant) {
        if (restaurant == null) {
            return 0;
        }
        return this.dataStore.findOrdersByRestaurant(restaurant).stream()
                .filter(order -> order.getStatus() == OrderStatus.PREPARING)
                .count();
    }

    public long countCookedOrders(Restaurant restaurant) {
        if (restaurant == null) {
            return 0;
        }
        return this.dataStore.findOrdersByRestaurant(restaurant).stream()
                .filter(order -> order.getStatus() == OrderStatus.COOKED)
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
        return order != null && order.getStatus().isNew();
    }

    public static boolean matchesFilter(Order order, String filter) {
        if (order == null) {
            return false;
        }
        if (filter == null || FILTER_ALL.equals(filter)) {
            return true;
        }
        return switch (filter) {
            case FILTER_NEW -> isNewOrder(order);
            case FILTER_PREPARING -> order.getStatus() == OrderStatus.PREPARING;
            case FILTER_COOKED -> order.getStatus() == OrderStatus.COOKED;
            case FILTER_DONE -> !order.isActive();
            case FILTER_ACTIVE -> order.isActive();
            default -> order.isActive();
        };
    }

    // ---------------------------------------------------------------- Restaurant staff workflow

    /** Role-checked accept: only Staff of the order's restaurant can record new orders and send them to Chef. */
    public void acceptOrder(RestaurantStaff actor, Order order) throws InvalidOperationException {
        requireOrderActor(actor, order);
        if (!actor.canAcceptOrRejectOrder()) {
            throw new InvalidOperationException(actor.getRole() + " is not permitted to record incoming orders");
        }
        acceptOrder(order);
    }

    /** Role-checked cooking completion: only Chef of the order's restaurant marks a preparing order as cooked. */
    public void markOrderCooked(RestaurantStaff actor, Order order) throws InvalidOperationException {
        requireOrderActor(actor, order);
        if (!actor.canMarkCookingDone()) {
            throw new InvalidOperationException(actor.getRole() + " is not permitted to mark cooking as completed");
        }
        markOrderCooked(order);
    }

    /** Role-checked confirm: only Staff of the order's restaurant moves a cooked order to WAITING_FOR_DRIVER. */
    public void markOrderReady(RestaurantStaff actor, Order order) throws InvalidOperationException {
        requireOrderActor(actor, order);
        if (!actor.canConfirmCookedOrder()) {
            throw new InvalidOperationException(actor.getRole() + " is not permitted to confirm cooked orders for driver pickup");
        }
        markOrderReady(order);
    }

    /** Role-checked reject: only Staff of the order's restaurant can reject new orders. */
    public void rejectOrder(RestaurantStaff actor, Order order) throws InvalidOperationException {
        requireOrderActor(actor, order);
        if (!actor.canAcceptOrRejectOrder()) {
            throw new InvalidOperationException(actor.getRole() + " is not permitted to reject orders");
        }
        rejectOrder(order);
    }

    /** Staff records a new order and sends cooking request to kitchen (PENDING/CONFIRMED -> PREPARING). */
    public void acceptOrder(Order order) throws InvalidOperationException {
        requireOrder(order);
        this.dataStore.syncFromDatabase();
        Order currentOrder = resolveOrder(order);
        if (!currentOrder.getStatus().isNew()) {
            throw new InvalidOperationException("Only new orders can be accepted (current status: "
                    + currentOrder.getStatus() + ")");
        }
        currentOrder.updateStatus(OrderStatus.PREPARING);
        this.dataStore.updateOrder(currentOrder);
    }

    /** Chef completes cooking and requests a Staff member to confirm and report ready (PREPARING -> COOKED). */
    public void markOrderCooked(Order order) throws InvalidOperationException {
        requireOrder(order);
        this.dataStore.syncFromDatabase();
        Order currentOrder = resolveOrder(order);
        if (currentOrder.getStatus() != OrderStatus.PREPARING) {
            throw new InvalidOperationException("Only orders being prepared can be marked as cooked (current status: "
                    + currentOrder.getStatus() + ")");
        }
        currentOrder.updateStatus(OrderStatus.COOKED);
        this.dataStore.updateOrder(currentOrder);
    }

    /** Staff confirms cooked order and marks it waiting for driver pickup (COOKED -> WAITING_FOR_DRIVER). */
    public void markOrderReady(Order order) throws InvalidOperationException {
        requireOrder(order);
        this.dataStore.syncFromDatabase();
        Order currentOrder = resolveOrder(order);
        if (currentOrder.getStatus() != OrderStatus.COOKED) {
            throw new InvalidOperationException("Only cooked orders awaiting staff confirmation can be sent to drivers (current status: "
                    + currentOrder.getStatus() + ")");
        }
        currentOrder.updateStatus(OrderStatus.WAITING_FOR_DRIVER);
        this.dataStore.updateOrder(currentOrder);
    }

    /** Restaurant rejects an order that has not been started yet (PENDING/CONFIRMED -> CANCELLED). */
    public void rejectOrder(Order order) throws InvalidOperationException {
        requireOrder(order);
        this.dataStore.syncFromDatabase();
        Order currentOrder = resolveOrder(order);
        if (!currentOrder.getStatus().isNew()) {
            throw new InvalidOperationException("Only new orders can be rejected (current status: "
                    + currentOrder.getStatus() + ")");
        }
        currentOrder.updateStatus(OrderStatus.CANCELLED);
        this.dataStore.updateOrder(currentOrder);
    }

    // ---------------------------------------------------------------- Driver workflow

    public void setDriverAvailability(Driver driver, boolean available) throws InvalidOperationException {
        requireDriver(driver);
        this.dataStore.syncFromDatabase();
        Driver currentDriver = resolveDriver(driver);
        if (available && getCurrentDeliveries(currentDriver).size() >= MAX_ACTIVE_DELIVERIES) {
            throw new InvalidOperationException("You have reached the maximum of " + MAX_ACTIVE_DELIVERIES
                    + " active deliveries. Complete one before taking new orders");
        }
        currentDriver.setAvailable(available);
        this.dataStore.updateUser(currentDriver);
    }

    public List<Order> getCurrentDeliveries(Driver driver) {
        requireDriver(driver);
        return this.dataStore.findOrdersByDriver(driver).stream()
                .filter(order -> order.getStatus() == OrderStatus.DELIVERING)
                .sorted(Comparator.comparing(Order::getOrderDate))
                .collect(Collectors.toList());
    }

    public Order getCurrentDelivery(Driver driver) {
        List<Order> active = getCurrentDeliveries(driver);
        return active.isEmpty() ? null : active.get(0);
    }

    /**
     * Driver picks up an order waiting for driver (WAITING_FOR_DRIVER -> DELIVERING).
     * A driver can carry up to {@link #MAX_ACTIVE_DELIVERIES} active orders concurrently;
     * availability turns off automatically once the limit is reached.
     */
    public void deliverOrder(Driver driver, Order order) throws InvalidOperationException {
        requireDriver(driver);
        requireOrder(order);
        this.dataStore.syncFromDatabase();
        Driver currentDriver = resolveDriver(driver);
        Order currentOrder = resolveOrder(order);
        if (!currentDriver.isAvailable()) {
            throw new InvalidOperationException("Turn on \"Available\" before accepting an order");
        }
        int activeCount = getCurrentDeliveries(currentDriver).size();
        if (activeCount >= MAX_ACTIVE_DELIVERIES) {
            throw new InvalidOperationException("You can deliver at most " + MAX_ACTIVE_DELIVERIES
                    + " orders at the same time");
        }
        if (currentOrder.getStatus() != OrderStatus.WAITING_FOR_DRIVER) {
            throw new InvalidOperationException("Order " + currentOrder.getOrderId() + " is not waiting for a driver (current status: "
                    + currentOrder.getStatus() + ")");
        }
        if (currentOrder.getDriver() != null) {
            throw new InvalidOperationException("Order " + currentOrder.getOrderId() + " has already been taken by another driver");
        }
        currentOrder.setDriver(currentDriver);
        currentOrder.updateStatus(OrderStatus.DELIVERING);
        if (activeCount + 1 >= MAX_ACTIVE_DELIVERIES) {
            currentDriver.setAvailable(false);
        }
        this.dataStore.updateOrder(currentOrder);
        this.dataStore.updateUser(currentDriver);
    }

    /** Driver hands the food to the customer (DELIVERING -> DELIVERED). */
    public void completeDelivery(Driver driver, Order order) throws InvalidOperationException {
        requireDriver(driver);
        requireOrder(order);
        this.dataStore.syncFromDatabase();
        Driver currentDriver = resolveDriver(driver);
        Order currentOrder = resolveOrder(order);
        if (!Objects.equals(currentOrder.getDriver(), currentDriver)) {
            throw new InvalidOperationException("Order " + currentOrder.getOrderId() + " is not assigned to you");
        }
        if (currentOrder.getStatus() != OrderStatus.DELIVERING) {
            throw new InvalidOperationException("Order " + currentOrder.getOrderId() + " is not being delivered (current status: "
                    + currentOrder.getStatus() + ")");
        }
        boolean wasAtCapacity = getCurrentDeliveries(currentDriver).size() >= MAX_ACTIVE_DELIVERIES;
        currentOrder.updateStatus(OrderStatus.DELIVERED);
        if (wasAtCapacity) {
            currentDriver.setAvailable(true);
        }
        this.dataStore.updateOrder(currentOrder);
        this.dataStore.updateUser(currentDriver);
    }

    private Order resolveOrder(Order order) {
        return this.dataStore.findOrderById(order.getOrderId()).orElse(order);
    }

    private Driver resolveDriver(Driver driver) {
        return this.dataStore.findUserById(driver.getUserId())
                .filter(Driver.class::isInstance)
                .map(Driver.class::cast)
                .orElse(driver);
    }

    private Customer resolveCustomer(Customer customer) {
        return this.dataStore.findUserById(customer.getUserId())
                .filter(Customer.class::isInstance)
                .map(Customer.class::cast)
                .orElse(customer);
    }

    private Restaurant resolveRestaurant(Restaurant restaurant) {
        return this.dataStore.findRestaurantById(restaurant.getRestaurantId()).orElse(restaurant);
    }

    private void requireOrderActor(RestaurantStaff actor, Order order) throws InvalidOperationException {
        requireOrder(order);
        if (actor == null) {
            throw new IllegalArgumentException("Staff member must not be null");
        }
        if (order.getRestaurant() == null || !actor.belongsToRestaurant(order.getRestaurant())) {
            throw new InvalidOperationException("You can only process orders for your own restaurant");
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
