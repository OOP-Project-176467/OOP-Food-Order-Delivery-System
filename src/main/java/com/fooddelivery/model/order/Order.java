package com.fooddelivery.model.order;

import com.fooddelivery.exception.InvalidVoucherException;
import com.fooddelivery.model.payment.Payment;
import com.fooddelivery.model.payment.Review;
import com.fooddelivery.model.payment.Voucher;
import com.fooddelivery.model.restaurant.Restaurant;
import com.fooddelivery.model.user.Customer;
import com.fooddelivery.model.user.Driver;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

public class Order {
    private static int orderCount = 0;

    private final String orderId;
    private final LocalDateTime orderDate;
    private final Customer customer;
    private final Restaurant restaurant;
    private final String deliveryAddress;
    private final List<OrderItem> items = new ArrayList<>();
    private OrderStatus status;
    private Voucher voucher;
    private double appliedDiscount;
    private Payment payment;
    private Review review;
    private Driver driver;

    public Order(Customer customer, Restaurant restaurant, String deliveryAddress, List<OrderItem> items) {
        if (customer == null || restaurant == null) {
            throw new IllegalArgumentException("Customer and restaurant must not be null");
        }
        if (deliveryAddress == null || deliveryAddress.isBlank()) {
            throw new IllegalArgumentException("Delivery address must not be blank");
        }
        if (items == null || items.isEmpty()) {
            throw new IllegalArgumentException("Order must contain at least one item");
        }
        this.orderId = nextOrderId();
        this.orderDate = LocalDateTime.now();
        this.customer = customer;
        this.restaurant = restaurant;
        this.deliveryAddress = deliveryAddress.trim();
        this.items.addAll(items);
        this.status = OrderStatus.PENDING;
    }

    private Order(String orderId, LocalDateTime orderDate, Customer customer, Restaurant restaurant,
                  String deliveryAddress, List<OrderItem> items, OrderStatus status,
                  Voucher voucher, double appliedDiscount, Payment payment, Review review) {
        if (orderId == null || orderId.isBlank()) {
            throw new IllegalArgumentException("Order ID must not be blank");
        }
        if (customer == null || restaurant == null) {
            throw new IllegalArgumentException("Customer and restaurant must not be null");
        }
        if (deliveryAddress == null || deliveryAddress.isBlank()) {
            throw new IllegalArgumentException("Delivery address must not be blank");
        }
        if (items == null || items.isEmpty()) {
            throw new IllegalArgumentException("Order must contain at least one item");
        }
        this.orderId = orderId;
        this.orderDate = orderDate == null ? LocalDateTime.now() : orderDate;
        this.customer = customer;
        this.restaurant = restaurant;
        this.deliveryAddress = deliveryAddress.trim();
        this.items.addAll(items);
        this.status = status == null ? OrderStatus.PENDING : status;
        this.voucher = voucher;
        double subtotal = getSubtotal();
        if (appliedDiscount < 0 || Double.isNaN(appliedDiscount) || Double.isInfinite(appliedDiscount)) {
            this.appliedDiscount = 0.0;
        } else {
            this.appliedDiscount = Math.min(appliedDiscount, subtotal);
        }
        this.payment = payment;
        this.review = review;
        syncOrderCount(orderId);
    }

    public static Order reconstitute(String orderId, LocalDateTime orderDate, Customer customer, Restaurant restaurant,
                                     String deliveryAddress, List<OrderItem> items, OrderStatus status,
                                     Voucher voucher, Payment payment, Review review) {
        double subtotal = items == null ? 0.0 : items.stream().mapToDouble(OrderItem::getSubtotal).sum();
        double discount = voucher == null ? 0.0 : Math.min(voucher.getDiscountAmount(), subtotal);
        return new Order(orderId, orderDate, customer, restaurant, deliveryAddress, items, status, voucher, discount, payment, review);
    }

    public static Order reconstitute(String orderId, LocalDateTime orderDate, Customer customer, Restaurant restaurant,
                                     String deliveryAddress, List<OrderItem> items, OrderStatus status,
                                     Voucher voucher, double appliedDiscount, Payment payment, Review review) {
        return new Order(orderId, orderDate, customer, restaurant, deliveryAddress, items, status, voucher, appliedDiscount, payment, review);
    }

    private static synchronized String nextOrderId() {
        return "ORD_" + (++orderCount);
    }

    private static synchronized void syncOrderCount(String orderId) {
        if (orderId != null && orderId.startsWith("ORD_")) {
            try {
                orderCount = Math.max(orderCount, Integer.parseInt(orderId.substring("ORD_".length())));
            } catch (NumberFormatException ignored) {
                // Non-numeric custom order IDs leave counter unchanged.
            }
        }
    }

    public double applyVoucher(Voucher voucher) throws InvalidVoucherException {
        if (this.status != OrderStatus.PENDING) {
            throw new InvalidVoucherException("Voucher can only be applied to a pending order");
        }
        if (this.voucher != null) {
            throw new InvalidVoucherException("A voucher has already been applied to this order");
        }
        if (voucher == null || !voucher.isValid()) {
            throw new InvalidVoucherException();
        }
        this.voucher = voucher;
        this.appliedDiscount = Math.min(voucher.getDiscountAmount(), getSubtotal());
        return getTotalAmount();
    }

    public void updateStatus(OrderStatus newStatus) {
        if (!this.status.canTransitionTo(newStatus)) {
            throw new IllegalStateException("Cannot change order status from " + this.status + " to " + newStatus);
        }
        this.status = newStatus;
    }

    public double getSubtotal() {
        return this.items.stream().mapToDouble(OrderItem::getSubtotal).sum();
    }

    public double getDiscount() {
        return this.appliedDiscount;
    }

    public double getTotalAmount() {
        return getSubtotal() - getDiscount();
    }

    public String getOrderId() { return this.orderId; }
    public LocalDateTime getOrderDate() { return this.orderDate; }
    public Customer getCustomer() { return this.customer; }
    public Restaurant getRestaurant() { return this.restaurant; }
    public String getDeliveryAddress() { return this.deliveryAddress; }
    public List<OrderItem> getItems() { return Collections.unmodifiableList(this.items); }
    public OrderStatus getStatus() { return this.status; }
    public Voucher getVoucher() { return this.voucher; }

    public Payment getPayment() { return this.payment; }
    public void setPayment(Payment payment) { this.payment = payment; }

    public boolean isActive() {
        return this.status.isActive();
    }

    public Driver getDriver() { return this.driver; }
    public void setDriver(Driver driver) { this.driver = driver; }

    public Review getReview() { return this.review; }
    public void setReview(Review review) { this.review = review; }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (!(obj instanceof Order other)) {
            return false;
        }
        return Objects.equals(this.orderId, other.orderId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(this.orderId);
    }

    @Override
    public String toString() {
        return orderId + " - " + restaurant.getName() + " - " + status + " (" + getTotalAmount() + ")";
    }
}
