package com.fooddelivery.service;

import com.fooddelivery.exception.InvalidOperationException;
import com.fooddelivery.model.order.Cart;
import com.fooddelivery.model.order.Order;
import com.fooddelivery.model.order.OrderStatus;
import com.fooddelivery.model.restaurant.Restaurant;
import com.fooddelivery.model.user.Chef;
import com.fooddelivery.model.user.Customer;
import com.fooddelivery.model.user.Driver;
import com.fooddelivery.model.user.Manager;
import com.fooddelivery.model.user.Staff;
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
        orderService.markOrderCooked(order);
        orderService.markOrderReady(order);
        return order;
    }

    @Test
    void testAcceptOrder_PendingOrder_ShouldBePreparing() throws Exception {
        Order order = newOrder();

        orderService.acceptOrder(order);

        assertEquals(OrderStatus.PREPARING, order.getStatus());
    }

    @Test
    void testMarkOrderReady_PendingOrder_ShouldThrowInvalidOperation() throws Exception {
        Order order = newOrder();

        assertThrows(InvalidOperationException.class, () -> orderService.markOrderReady(order));
        assertEquals(OrderStatus.PENDING, order.getStatus());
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

        assertEquals(OrderStatus.CANCELLED, order.getStatus());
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
    void testDeliverOrder_AvailableDriver_ShouldAssignAndAllowUpToFiveConcurrentOrders() throws Exception {
        orderService.setDriverAvailability(driver, true);
        Order first = readyOrder();

        orderService.deliverOrder(driver, first);

        assertSame(driver, first.getDriver());
        assertEquals(OrderStatus.DELIVERING, first.getStatus());
        assertTrue(driver.isAvailable());
        assertEquals(1, orderService.getCurrentDeliveries(driver).size());
        assertSame(first, orderService.getCurrentDelivery(driver));
        assertTrue(dataStore.findOrdersWaitingForDriver().isEmpty());

        // Driver can pick up 4 more orders (total 5) before reaching capacity.
        for (int i = 2; i <= OrderService.MAX_ACTIVE_DELIVERIES; i++) {
            Order next = readyOrder();
            orderService.deliverOrder(driver, next);
            assertEquals(i, orderService.getCurrentDeliveries(driver).size());
            assertEquals(i < OrderService.MAX_ACTIVE_DELIVERIES, driver.isAvailable());
        }

        // At capacity (5/5), driver is auto-marked unavailable and cannot take a 6th order or turn Available back on.
        Order sixth = readyOrder();
        assertFalse(driver.isAvailable());
        assertThrows(InvalidOperationException.class, () -> orderService.setDriverAvailability(driver, true));
        assertThrows(InvalidOperationException.class, () -> orderService.deliverOrder(driver, sixth));

        // Completing 1 order frees capacity and automatically restores availability.
        orderService.completeDelivery(driver, first);
        assertEquals(OrderStatus.DELIVERED, first.getStatus());
        assertEquals(OrderService.MAX_ACTIVE_DELIVERIES - 1, orderService.getCurrentDeliveries(driver).size());
        assertTrue(driver.isAvailable());

        orderService.deliverOrder(driver, sixth);
        assertEquals(OrderService.MAX_ACTIVE_DELIVERIES, orderService.getCurrentDeliveries(driver).size());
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
    void testSetDriverAvailability_WhileUnderCapacity_ShouldAllowTogglingOfflineAndOnline() throws Exception {
        Order order = readyOrder();
        orderService.setDriverAvailability(driver, true);
        orderService.deliverOrder(driver, order);

        orderService.setDriverAvailability(driver, false);
        assertFalse(driver.isAvailable());

        orderService.setDriverAvailability(driver, true);
        assertTrue(driver.isAvailable());
    }

    @Test
    void testCompleteDelivery_AssignedDriver_ShouldBeDeliveredAndReviewable() throws Exception {
        Order order = readyOrder();
        orderService.setDriverAvailability(driver, true);
        orderService.deliverOrder(driver, order);

        orderService.completeDelivery(driver, order);

        assertEquals(OrderStatus.DELIVERED, order.getStatus());
        assertTrue(driver.isAvailable());
        assertNull(orderService.getCurrentDelivery(driver));
        assertNotNull(orderService.submitReview(order, 5, "Fast delivery"));
    }

    @Test
    void testCompleteDelivery_OtherDriver_ShouldThrowInvalidOperation() throws Exception {
        Order order = readyOrder();
        orderService.setDriverAvailability(driver, true);
        orderService.deliverOrder(driver, order);

        assertThrows(InvalidOperationException.class, () -> orderService.completeDelivery(otherDriver, order));
        assertEquals(OrderStatus.DELIVERING, order.getStatus());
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
    void testRoleBasedOrderWorkflow_StaffChefManager_ShouldEnforceStrictHandoff() throws Exception {
        Manager manager = (Manager) dataStore.authenticate("manager", DataStore.DEFAULT_PASSWORD);
        StaffManagementService staffMgmt = new StaffManagementService(dataStore);
        Staff staff1 = staffMgmt.createStaffAccount(manager, restaurant, "", "");
        Staff staff2 = staffMgmt.createStaffAccount(manager, restaurant, "", "");
        Chef chef = staffMgmt.createChefAccount(manager, restaurant, "", "");
        Restaurant res2 = dataStore.findRestaurantById("RES_2").orElseThrow();
        Staff otherRestaurantStaff = staffMgmt.createStaffAccount(manager, res2, "", "");

        Order order = newOrder();

        // Chef only sees orders sent by Staff (not PENDING/CONFIRMED orders).
        assertTrue(orderService.getRestaurantOrdersForStaff(chef, restaurant, OrderService.FILTER_ALL).isEmpty());

        // Chef, Manager, and other-restaurant Staff cannot accept incoming orders.
        assertThrows(InvalidOperationException.class, () -> orderService.acceptOrder(chef, order));
        assertThrows(InvalidOperationException.class, () -> orderService.rejectOrder(chef, order));
        assertThrows(InvalidOperationException.class, () -> orderService.acceptOrder(manager, order));
        assertThrows(InvalidOperationException.class, () -> orderService.acceptOrder(otherRestaurantStaff, order));

        // Step 1: Staff records order -> PREPARING (sent to Chef).
        orderService.acceptOrder(staff1, order);
        assertEquals(OrderStatus.PREPARING, order.getStatus());
        assertEquals(1, orderService.getRestaurantOrdersForStaff(chef, restaurant, OrderService.FILTER_PREPARING).size());

        // Staff and Manager cannot mark cooking completed, and Staff cannot skip directly to READY.
        assertThrows(InvalidOperationException.class, () -> orderService.markOrderCooked(staff1, order));
        assertThrows(InvalidOperationException.class, () -> orderService.markOrderCooked(manager, order));
        assertThrows(InvalidOperationException.class, () -> orderService.markOrderReady(staff1, order));

        // Step 2: Chef completes cooking -> COOKED (notifies any Staff to report ready).
        orderService.markOrderCooked(chef, order);
        assertEquals(OrderStatus.COOKED, order.getStatus());
        assertEquals(1, orderService.countCookedOrders(restaurant));
        assertTrue(dataStore.findOrdersWaitingForDriver().isEmpty());

        // Chef and Manager cannot confirm COOKED -> READY.
        assertThrows(InvalidOperationException.class, () -> orderService.markOrderReady(chef, order));
        assertThrows(InvalidOperationException.class, () -> orderService.markOrderReady(manager, order));

        // Step 3: Any Staff of the restaurant (e.g. staff_2) confirms -> WAITING_FOR_DRIVER -> Driver can pick up.
        orderService.markOrderReady(staff2, order);
        assertEquals(OrderStatus.WAITING_FOR_DRIVER, order.getStatus());
        assertEquals(1, dataStore.findOrdersWaitingForDriver().size());
    }
}
