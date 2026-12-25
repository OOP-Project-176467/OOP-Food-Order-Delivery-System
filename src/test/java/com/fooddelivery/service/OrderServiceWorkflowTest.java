package com.fooddelivery.service;

import com.fooddelivery.exception.InvalidOperationException;
import com.fooddelivery.model.order.Cart;
import com.fooddelivery.model.order.Order;
import com.fooddelivery.model.payment.CashOnDeliveryGateway;
import com.fooddelivery.model.payment.ExternalPaymentGateway;
import com.fooddelivery.model.payment.Payment;
import com.fooddelivery.model.restaurant.Restaurant;
import com.fooddelivery.model.user.Customer;
import com.fooddelivery.model.user.Driver;
import com.fooddelivery.util.PasswordUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class OrderServiceWorkflowTest {
    private DataStore dataStore;
    private OrderService orderService;
    private Customer customer;
    private Restaurant restaurant;
    private Driver driver;
    private Driver otherDriver;

    @BeforeEach
    void setUp() throws Exception {
        dataStore = new DataStore();
        orderService = new OrderService(dataStore);
        customer = (Customer) dataStore.authenticate("customer", DataStore.DEFAULT_PASSWORD);
        driver = (Driver) dataStore.authenticate("driver", DataStore.DEFAULT_PASSWORD);
        otherDriver = new Driver("driver2", PasswordUtil.hash("123456"), "d2@x.com", "0901000009", "30A-99999");
        dataStore.registerUser(otherDriver);
        restaurant = dataStore.findRestaurantById("RES_1").orElseThrow();
    }

    private Order newOrder() throws Exception {
        Cart cart = new Cart();
        cart.addItem(restaurant.getMenu().findItem("ITEM_1"), 1);
        return orderService.placeOrder(customer, restaurant, cart, null);
    }

    private Order readyOrder() throws Exception {
        Order order = newOrder();
        orderService.acceptOrder(order);
        orderService.markOrderReady(order);
        return order;
    }

    @Test
    void testAcceptOrder_PendingOrder_ShouldBePreparing() throws Exception {
        Order order = newOrder();

        orderService.acceptOrder(order);

        assertEquals(Order.STATUS_PREPARING, order.getStatus());
    }

    @Test
    void testMarkOrderReady_PendingOrder_ShouldThrowInvalidOperation() throws Exception {
        Order order = newOrder();

        assertThrows(InvalidOperationException.class, () -> orderService.markOrderReady(order));
        assertEquals(Order.STATUS_PENDING, order.getStatus());
    }

    @Test
    void testRejectOrder_PreparingOrder_ShouldThrowInvalidOperation() throws Exception {
        Order order = newOrder();
        orderService.acceptOrder(order);

        assertThrows(InvalidOperationException.class, () -> orderService.rejectOrder(order));
    }

    @Test
    void testRejectOrder_PendingOrder_ShouldBeCancelled() throws Exception {
        Order order = newOrder();

        orderService.rejectOrder(order);

        assertEquals(Order.STATUS_CANCELLED, order.getStatus());
        assertFalse(order.isActive());
    }

    @Test
    void testFindOrdersWaitingForDriver_ReadyOrder_ShouldBeListed() throws Exception {
        Order order = readyOrder();
        newOrder();

        assertEquals(1, dataStore.findOrdersWaitingForDriver().size());
        assertSame(order, dataStore.findOrdersWaitingForDriver().get(0));
    }

    @Test
    void testDeliverOrder_AvailableDriver_ShouldAssignAndStartDelivering() throws Exception {
        Order order = readyOrder();
        orderService.setDriverAvailability(driver, true);

        orderService.deliverOrder(driver, order);

        assertSame(driver, order.getDriver());
        assertEquals(Order.STATUS_DELIVERING, order.getStatus());
        assertFalse(driver.getAvailable());
        assertSame(order, orderService.getCurrentDelivery(driver));
        assertTrue(dataStore.findOrdersWaitingForDriver().isEmpty());
    }

    @Test
    void testDeliverOrder_UnavailableDriver_ShouldThrowInvalidOperation() throws Exception {
        Order order = readyOrder();
        orderService.setDriverAvailability(driver, false);

        assertThrows(InvalidOperationException.class, () -> orderService.deliverOrder(driver, order));
        assertNull(order.getDriver());
    }

    @Test
    void testDeliverOrder_OrderNotReady_ShouldThrowInvalidOperation() throws Exception {
        Order order = newOrder();
        orderService.setDriverAvailability(driver, true);

        assertThrows(InvalidOperationException.class, () -> orderService.deliverOrder(driver, order));
    }

    @Test
    void testDeliverOrder_TakenByAnotherDriver_ShouldThrowInvalidOperation() throws Exception {
        Order order = readyOrder();
        orderService.setDriverAvailability(driver, true);
        orderService.setDriverAvailability(otherDriver, true);
        orderService.deliverOrder(driver, order);

        assertThrows(InvalidOperationException.class, () -> orderService.deliverOrder(otherDriver, order));
        assertSame(driver, order.getDriver());
    }

    @Test
    void testSetDriverAvailability_WhileDelivering_ShouldThrowInvalidOperation() throws Exception {
        Order order = readyOrder();
        orderService.setDriverAvailability(driver, true);
        orderService.deliverOrder(driver, order);

        assertThrows(InvalidOperationException.class, () -> orderService.setDriverAvailability(driver, true));
    }

    @Test
    void testCompleteDelivery_AssignedDriver_ShouldBeDeliveredAndReviewable() throws Exception {
        Order order = readyOrder();
        orderService.setDriverAvailability(driver, true);
        orderService.deliverOrder(driver, order);

        orderService.completeDelivery(driver, order);

        assertEquals(Order.STATUS_DELIVERED, order.getStatus());
        assertTrue(driver.getAvailable());
        assertNull(orderService.getCurrentDelivery(driver));
        assertNotNull(orderService.submitReview(order, 5, "Fast delivery"));
    }

    @Test
    void testCompleteDelivery_OtherDriver_ShouldThrowInvalidOperation() throws Exception {
        Order order = readyOrder();
        orderService.setDriverAvailability(driver, true);
        orderService.deliverOrder(driver, order);

        assertThrows(InvalidOperationException.class, () -> orderService.completeDelivery(otherDriver, order));
        assertEquals(Order.STATUS_DELIVERING, order.getStatus());
    }

    @Test
    void testSubmitReview_InvalidRating_ShouldThrowException() throws Exception {
        Order order = readyOrder();
        orderService.setDriverAvailability(driver, true);
        orderService.deliverOrder(driver, order);
        orderService.completeDelivery(driver, order);

        assertThrows(IllegalArgumentException.class, () -> orderService.submitReview(order, 0, "Bad"));
        assertNull(order.getReview());
    }

    @Test
    void testPayOrder_CashOnDelivery_ShouldStayPendingUntilDelivered() throws Exception {
        Order order = newOrder();

        assertTrue(orderService.payOrder(order, new CashOnDeliveryGateway()));
        assertEquals(Order.STATUS_CONFIRMED, order.getStatus());
        assertEquals(Payment.STATUS_PENDING, order.getPayment().getStatus());

        orderService.acceptOrder(order);
        orderService.markOrderReady(order);
        orderService.setDriverAvailability(driver, true);
        orderService.deliverOrder(driver, order);
        assertEquals(Payment.STATUS_PENDING, order.getPayment().getStatus());

        orderService.completeDelivery(driver, order);
        assertEquals(Payment.STATUS_COMPLETED, order.getPayment().getStatus());
        dataStore.reloadFromDatabase();
        assertEquals(Payment.STATUS_COMPLETED,
                dataStore.findOrderById(order.getOrderId()).orElseThrow().getPayment().getStatus());
    }

    @Test
    void testRejectOrder_PaidOnline_ShouldRefundAndPersist() throws Exception {
        Order order = newOrder();
        orderService.payOrder(order, new ExternalPaymentGateway());

        orderService.rejectOrder(order);

        assertEquals(Payment.STATUS_REFUNDED, order.getPayment().getStatus());
        dataStore.reloadFromDatabase();
        assertEquals(Payment.STATUS_REFUNDED,
                dataStore.findOrderById(order.getOrderId()).orElseThrow().getPayment().getStatus());
    }

    @Test
    void testRejectOrder_CashOnDelivery_ShouldNotRefund() throws Exception {
        Order order = newOrder();
        orderService.payOrder(order, new CashOnDeliveryGateway());

        orderService.rejectOrder(order);

        assertEquals(Order.STATUS_CANCELLED, order.getStatus());
        assertEquals(Payment.STATUS_PENDING, order.getPayment().getStatus());
    }
}
