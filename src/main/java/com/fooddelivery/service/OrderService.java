package com.fooddelivery.service;

import com.fooddelivery.exception.EmptyCartException;
import com.fooddelivery.exception.InvalidOperationException;
import com.fooddelivery.exception.InvalidVoucherException;
import com.fooddelivery.exception.ItemNotFoundException;
import com.fooddelivery.model.order.Cart;
import com.fooddelivery.model.order.CartItem;
import com.fooddelivery.model.order.Order;
import com.fooddelivery.model.order.OrderItem;
import com.fooddelivery.model.payment.IPaymentGateway;
import com.fooddelivery.model.payment.Payment;
import com.fooddelivery.model.payment.Review;
import com.fooddelivery.model.payment.Voucher;
import com.fooddelivery.model.restaurant.MenuItem;
import com.fooddelivery.model.restaurant.Restaurant;
import com.fooddelivery.model.user.Customer;
import com.fooddelivery.model.user.Driver;

import java.util.ArrayList;
import java.util.List;

public class OrderService {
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

    public double applyVoucher(Order order, String voucherCode) throws InvalidVoucherException {
        requireOrder(order);
        Voucher voucher = this.dataStore.findVoucherByCode(voucherCode)
                .orElseThrow(() -> new InvalidVoucherException("Voucher " + voucherCode + " does not exist"));
        double updatedTotal = order.applyVoucher(voucher);
        this.dataStore.updateOrder(order);
        return updatedTotal;
    }

    public boolean payOrder(Order order, IPaymentGateway gateway) {
        requireOrder(order);
        if (!Order.STATUS_PENDING.equals(order.getStatus())) {
            throw new IllegalStateException("Only pending orders can be paid");
        }
        Payment payment = new Payment(order.getTotalAmount());
        order.setPayment(payment);
        boolean success = payment.makePayment(gateway);
        if (success) {
            order.updateStatus(Order.STATUS_CONFIRMED);
        }
        this.dataStore.updateOrder(order);
        return success;
    }

    public void updateOrderStatus(Order order, String newStatus) {
        requireOrder(order);
        order.updateStatus(newStatus);
        this.dataStore.updateOrder(order);
    }

    public Review submitReview(Order order, int rating, String comment) {
        requireOrder(order);
        if (!Order.STATUS_DELIVERED.equals(order.getStatus())) {
            throw new IllegalStateException("Only delivered orders can be reviewed");
        }
        if (order.getReview() != null) {
            throw new IllegalStateException("This order has already been reviewed");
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

    /** Restaurant rejects an order that has not been started yet (PENDING/CONFIRMED -> CANCELLED). */
    public void rejectOrder(Order order) throws InvalidOperationException {
        requireOrder(order);
        if (!Order.STATUS_PENDING.equals(order.getStatus()) && !Order.STATUS_CONFIRMED.equals(order.getStatus())) {
            throw new InvalidOperationException("Only new orders can be rejected (current status: "
                    + order.getStatus() + ")");
        }
        order.updateStatus(Order.STATUS_CANCELLED);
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

    /** Driver hands the food to the customer (DELIVERING -> DELIVERED). */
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
        driver.setAvailable(true);
        this.dataStore.updateOrder(order);
        this.dataStore.updateUser(driver);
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
