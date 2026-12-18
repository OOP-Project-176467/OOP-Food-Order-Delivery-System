package com.fooddelivery.service;

import com.fooddelivery.exception.EmptyCartException;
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
        this.dataStore.updateOrder(order);
        return review;
    }

    private void requireOrder(Order order) {
        if (order == null) {
            throw new IllegalArgumentException("Order must not be null");
        }
    }
}
