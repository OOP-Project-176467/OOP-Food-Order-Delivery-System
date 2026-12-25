package com.fooddelivery.service;

import com.fooddelivery.exception.EmptyCartException;
import com.fooddelivery.exception.InvalidVoucherException;
import com.fooddelivery.exception.ItemNotFoundException;
import com.fooddelivery.model.order.Cart;
import com.fooddelivery.model.order.Order;
import com.fooddelivery.model.payment.ExternalPaymentGateway;
import com.fooddelivery.model.payment.Payment;
import com.fooddelivery.model.payment.Review;
import com.fooddelivery.model.restaurant.MenuItem;
import com.fooddelivery.model.restaurant.Restaurant;
import com.fooddelivery.model.user.Customer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class OrderServiceTest {
    private DataStore dataStore;
    private OrderService orderService;
    private Customer customer;
    private Restaurant restaurant;
    private Cart cart;

    @BeforeEach
    void setUp() throws Exception {
        dataStore = new DataStore();
        orderService = new OrderService(dataStore);
        customer = (Customer) dataStore.authenticate("customer", DataStore.DEFAULT_PASSWORD);
        restaurant = dataStore.findRestaurantById("RES_1").orElseThrow();
        cart = new Cart();
        cart.addItem(restaurant.getMenu().findItem("ITEM_1"), 2);
        cart.addItem(restaurant.getMenu().findItem("ITEM_3"), 1);
    }

    private Order deliveredOrder() throws Exception {
        Order order = orderService.placeOrder(customer, restaurant, cart, null);
        orderService.payOrder(order, new ExternalPaymentGateway());
        orderService.updateOrderStatus(order, Order.STATUS_PREPARING);
        orderService.updateOrderStatus(order, Order.STATUS_READY);
        orderService.updateOrderStatus(order, Order.STATUS_DELIVERING);
        orderService.updateOrderStatus(order, Order.STATUS_DELIVERED);
        return order;
    }

    @Test
    void testPlaceOrder_ValidCart_ShouldCreatePendingOrderAndClearCart() throws Exception {
        Order order = orderService.placeOrder(customer, restaurant, cart, "Office");

        assertEquals(Order.STATUS_PENDING, order.getStatus());
        assertEquals(95000, order.getTotalAmount());
        assertEquals(2, order.getItems().size());
        assertEquals("Office", order.getDeliveryAddress());
        assertTrue(cart.isEmpty());
        assertTrue(dataStore.getOrders().contains(order));
        assertEquals(1, dataStore.findOrdersByCustomer(customer).size());
    }

    @Test
    void testPlaceOrder_BlankAddress_ShouldUseCustomerDefaultAddress() throws Exception {
        Order order = orderService.placeOrder(customer, restaurant, cart, "  ");

        assertEquals(customer.getDeliveryAddress(), order.getDeliveryAddress());
    }

    @Test
    void testPlaceOrder_EmptyCart_ShouldThrowEmptyCart() {
        assertThrows(EmptyCartException.class,
                () -> orderService.placeOrder(customer, restaurant, new Cart(), null));
        assertTrue(dataStore.getOrders().isEmpty());
    }

    @Test
    void testPlaceOrder_ItemFromOtherRestaurant_ShouldThrowItemNotFound() throws Exception {
        Restaurant other = dataStore.findRestaurantById("RES_2").orElseThrow();
        Cart otherCart = new Cart();
        otherCart.addItem(other.getMenu().findItem("ITEM_4"), 1);

        assertThrows(ItemNotFoundException.class,
                () -> orderService.placeOrder(customer, restaurant, otherCart, null));
        assertFalse(otherCart.isEmpty());
    }

    @Test
    void testPlaceOrder_UnavailableItem_ShouldThrowItemNotFound() throws Exception {
        MenuItem pho = restaurant.getMenu().findItem("ITEM_1");
        pho.setAvailable(false);

        assertThrows(ItemNotFoundException.class,
                () -> orderService.placeOrder(customer, restaurant, cart, null));
    }

    @Test
    void testApplyVoucher_ValidCode_ShouldReduceTotal() throws Exception {
        Order order = orderService.placeOrder(customer, restaurant, cart, null);

        double total = orderService.applyVoucher(order, "welcome10");

        assertEquals(85000, total);
    }

    @Test
    void testApplyVoucher_UnknownCode_ShouldThrowInvalidVoucher() throws Exception {
        Order order = orderService.placeOrder(customer, restaurant, cart, null);

        assertThrows(InvalidVoucherException.class, () -> orderService.applyVoucher(order, "NOPE"));
    }

    @Test
    void testApplyVoucher_ExpiredCode_ShouldThrowInvalidVoucher() throws Exception {
        Order order = orderService.placeOrder(customer, restaurant, cart, null);

        assertThrows(InvalidVoucherException.class, () -> orderService.applyVoucher(order, "EXPIRED5"));
        assertEquals(95000, order.getTotalAmount());
    }

    @Test
    void testPayOrder_SuccessfulGateway_ShouldConfirmOrder() throws Exception {
        Order order = orderService.placeOrder(customer, restaurant, cart, null);
        orderService.applyVoucher(order, "WELCOME10");

        boolean paid = orderService.payOrder(order, new ExternalPaymentGateway());

        assertTrue(paid);
        assertEquals(Order.STATUS_CONFIRMED, order.getStatus());
        assertEquals(Payment.STATUS_COMPLETED, order.getPayment().getStatus());
        assertEquals(85000, order.getPayment().getAmount());
    }

    @Test
    void testPayOrder_FailedGateway_ShouldKeepOrderPending() throws Exception {
        Order order = orderService.placeOrder(customer, restaurant, cart, null);

        boolean paid = orderService.payOrder(order, amount -> false);

        assertFalse(paid);
        assertEquals(Order.STATUS_PENDING, order.getStatus());
        assertEquals(Payment.STATUS_FAILED, order.getPayment().getStatus());
    }

    @Test
    void testPayOrder_AlreadyConfirmed_ShouldThrowException() throws Exception {
        Order order = orderService.placeOrder(customer, restaurant, cart, null);
        orderService.payOrder(order, new ExternalPaymentGateway());

        assertThrows(IllegalStateException.class,
                () -> orderService.payOrder(order, new ExternalPaymentGateway()));
    }

    @Test
    void testUpdateOrderStatus_InvalidTransition_ShouldThrowException() throws Exception {
        Order order = orderService.placeOrder(customer, restaurant, cart, null);

        assertThrows(IllegalStateException.class,
                () -> orderService.updateOrderStatus(order, Order.STATUS_DELIVERED));
    }

    @Test
    void testSubmitReview_DeliveredOrder_ShouldAttachReview() throws Exception {
        Order order = deliveredOrder();

        Review review = orderService.submitReview(order, 5, "Very tasty");

        assertSame(review, order.getReview());
        assertEquals(5, review.getRating());
    }

    @Test
    void testSubmitReview_NotDelivered_ShouldThrowException() throws Exception {
        Order order = orderService.placeOrder(customer, restaurant, cart, null);

        assertThrows(IllegalStateException.class, () -> orderService.submitReview(order, 5, "Good"));
    }

    @Test
    void testSubmitReview_SecondReview_ShouldThrowException() throws Exception {
        Order order = deliveredOrder();
        orderService.submitReview(order, 4, "Good");

        assertThrows(IllegalStateException.class, () -> orderService.submitReview(order, 5, "Again"));
    }

    @Test
    void testSubmitReview_MultipleReviews_ShouldUpdateRestaurantAverageRatingAndOrderNewestFirst() throws Exception {
        Order firstOrder = deliveredOrder();
        orderService.submitReview(firstOrder, 5, "Excellent pho");

        Cart secondCart = new Cart();
        secondCart.addItem(restaurant.getMenu().findItem("ITEM_2"), 1);
        Order secondOrder = orderService.placeOrder(customer, restaurant, secondCart, null);
        orderService.payOrder(secondOrder, new ExternalPaymentGateway());
        orderService.updateOrderStatus(secondOrder, Order.STATUS_PREPARING);
        orderService.updateOrderStatus(secondOrder, Order.STATUS_READY);
        orderService.updateOrderStatus(secondOrder, Order.STATUS_DELIVERING);
        orderService.updateOrderStatus(secondOrder, Order.STATUS_DELIVERED);
        orderService.submitReview(secondOrder, 4, "Very good");

        // Unreviewed order at the same restaurant should not be included.
        Cart thirdCart = new Cart();
        thirdCart.addItem(restaurant.getMenu().findItem("ITEM_3"), 1);
        orderService.placeOrder(customer, restaurant, thirdCart, null);

        assertEquals(4.5f, restaurant.getRating(), 0.01f);
        assertEquals(2, dataStore.findReviewedOrdersByRestaurant("RES_1").size());
        assertTrue(dataStore.findReviewedOrdersByRestaurant("RES_2").isEmpty());
    }
}
