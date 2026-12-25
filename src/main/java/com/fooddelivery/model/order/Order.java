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

public class Order {
    public static final String STATUS_PENDING = "PENDING";
    public static final String STATUS_CONFIRMED = "CONFIRMED";
    public static final String STATUS_PREPARING = "PREPARING";
    public static final String STATUS_READY = "READY";
    public static final String STATUS_DELIVERING = "DELIVERING";
    public static final String STATUS_DELIVERED = "DELIVERED";
    public static final String STATUS_CANCELLED = "CANCELLED";

    private static int orderCount = 0;

    private final String orderId;
    private final LocalDateTime orderDate;
    private final Customer customer;
    private final Restaurant restaurant;
    private final String deliveryAddress;
    private final List<OrderItem> items = new ArrayList<>();
    private String status;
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
        this.orderId = "ORD_" + (++orderCount);
        this.orderDate = LocalDateTime.now();
        this.customer = customer;
        this.restaurant = restaurant;
        this.deliveryAddress = deliveryAddress.trim();
        this.items.addAll(items);
        this.status = STATUS_PENDING;
    }

    private Order(String orderId, LocalDateTime orderDate, Customer customer, Restaurant restaurant,
                  String deliveryAddress, List<OrderItem> items, String status,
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
        this.status = (status == null || status.isBlank()) ? STATUS_PENDING : status;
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
                                     String deliveryAddress, List<OrderItem> items, String status,
                                     Voucher voucher, Payment payment, Review review) {
        double subtotal = items == null ? 0.0 : items.stream().mapToDouble(OrderItem::getSubtotal).sum();
        double discount = voucher == null ? 0.0 : Math.min(voucher.getDiscountAmount(), subtotal);
        return new Order(orderId, orderDate, customer, restaurant, deliveryAddress, items, status, voucher, discount, payment, review);
    }

    public static Order reconstitute(String orderId, LocalDateTime orderDate, Customer customer, Restaurant restaurant,
                                     String deliveryAddress, List<OrderItem> items, String status,
                                     Voucher voucher, double appliedDiscount, Payment payment, Review review) {
        return new Order(orderId, orderDate, customer, restaurant, deliveryAddress, items, status, voucher, appliedDiscount, payment, review);
    }

    private static void syncOrderCount(String orderId) {
        if (orderId != null && orderId.startsWith("ORD_")) {
            try {
                orderCount = Math.max(orderCount, Integer.parseInt(orderId.substring("ORD_".length())));
            } catch (NumberFormatException ignored) {
                // Non-numeric custom order IDs leave counter unchanged.
            }
        }
    }

    public double applyVoucher(Voucher voucher) throws InvalidVoucherException {
        if (!STATUS_PENDING.equals(this.status)) {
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

    public void updateStatus(String newStatus) {
        if (!canMoveTo(newStatus)) {
            throw new IllegalStateException("Cannot change order status from " + this.status + " to " + newStatus);
        }
        this.status = newStatus;
    }

    private boolean canMoveTo(String newStatus) {
        if (newStatus == null) {
            return false;
        }
        switch (this.status) {
            case STATUS_PENDING:
                return STATUS_CONFIRMED.equals(newStatus)
                        || STATUS_PREPARING.equals(newStatus)
                        || STATUS_CANCELLED.equals(newStatus);
            case STATUS_CONFIRMED:
                return STATUS_PREPARING.equals(newStatus) || STATUS_CANCELLED.equals(newStatus);
            case STATUS_PREPARING:
                return STATUS_READY.equals(newStatus);
            case STATUS_READY:
                return STATUS_DELIVERING.equals(newStatus);
            case STATUS_DELIVERING:
                return STATUS_DELIVERED.equals(newStatus);
            default:
                return false;
        }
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
    public String getStatus() { return this.status; }
    public Voucher getVoucher() { return this.voucher; }

    public Payment getPayment() { return this.payment; }
    public void setPayment(Payment payment) { this.payment = payment; }

    public boolean isActive() {
        return !STATUS_DELIVERED.equals(this.status) && !STATUS_CANCELLED.equals(this.status);
    }

    public Driver getDriver() { return this.driver; }
    public void setDriver(Driver driver) { this.driver = driver; }

    public Review getReview() { return this.review; }
    public void setReview(Review review) { this.review = review; }

    @Override
    public String toString() {
        return orderId + " - " + restaurant.getName() + " - " + status + " (" + getTotalAmount() + ")";
    }
}
