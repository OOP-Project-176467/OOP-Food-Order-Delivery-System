package com.fooddelivery.service;

import com.fooddelivery.model.order.Cart;
import com.fooddelivery.model.order.Order;
import com.fooddelivery.model.order.OrderStatus;
import com.fooddelivery.model.payment.ExternalPaymentGateway;
import com.fooddelivery.model.restaurant.MenuItem;
import com.fooddelivery.model.restaurant.Restaurant;
import com.fooddelivery.model.user.Customer;
import com.fooddelivery.model.user.Driver;
import com.fooddelivery.model.user.RestaurantStaff;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Definition-of-Done scenarios for issue #7 (order tracking, review, driver delivery)
 * and issue #8 (staff menu management, admin management), run against one shared DataStore.
 */
class EndToEndFlowTest {
    private DataStore dataStore;
    private OrderService orderService;
    private MenuService menuService;
    private Customer customer;
    private RestaurantStaff staff;
    private Driver driver;
    private Restaurant restaurant;

    @BeforeEach
    void setUp() throws Exception {
        dataStore = new DataStore();
        orderService = new OrderService(dataStore);
        menuService = new MenuService(dataStore);
        customer = (Customer) dataStore.authenticate("customer", DataStore.DEFAULT_PASSWORD);
        staff = (RestaurantStaff) dataStore.authenticate("staff", DataStore.DEFAULT_PASSWORD);
        driver = (Driver) dataStore.authenticate("driver", DataStore.DEFAULT_PASSWORD);
        restaurant = menuService.findRestaurantOf(staff);
    }

    @Test
    void testIssue7Flow_DriverCompletesOrder_CustomerSeesDeliveredAndReviews() throws Exception {
        Cart cart = new Cart();
        cart.addItem(restaurant.getMenu().findItem("ITEM_1"), 2);
        Order order = orderService.placeOrder(customer, restaurant, cart, null);
        orderService.payOrder(order, new ExternalPaymentGateway());

        // Staff: CONFIRMED -> PREPARING -> READY
        assertTrue(dataStore.findOrdersByRestaurant(restaurant).contains(order));
        orderService.acceptOrder(order);
        orderService.markOrderReady(order);

        // Driver: goes online, picks it up, delivers it
        orderService.setDriverAvailability(driver, true);
        assertTrue(dataStore.findOrdersWaitingForDriver().contains(order));
        orderService.deliverOrder(driver, order);
        Order seenByCustomer = dataStore.findOrdersByCustomer(customer).get(0);
        assertEquals(OrderStatus.DELIVERING, seenByCustomer.getStatus());
        assertSame(driver, seenByCustomer.getDriver());
        orderService.completeDelivery(driver, order);

        // Customer: sees DELIVERED and reviews it
        assertEquals(OrderStatus.DELIVERED, dataStore.findOrdersByCustomer(customer).get(0).getStatus());
        orderService.submitReview(order, 4, "Hot and fresh");
        assertEquals(4, dataStore.findOrderById(order.getOrderId()).orElseThrow().getReview().getRating());
    }

    @Test
    void testIssue8Flow_StaffEditsMenu_CustomerMenuShowsNewData() throws Exception {
        MenuItem added = menuService.addMenuItem(restaurant, "Pho cuon", "Rolled pho", "60000", true);
        menuService.updateMenuItem(restaurant, "ITEM_2", "Pho ga dac biet", "Special chicken pho", "48000", false);

        // CustomerMainView reads the restaurant's menu from the same DataStore
        Restaurant forCustomer = dataStore.findRestaurantById(restaurant.getRestaurantId()).orElseThrow();
        assertTrue(forCustomer.getMenu().getItems().contains(added));
        MenuItem edited = forCustomer.getMenu().findItem("ITEM_2");
        assertEquals("Pho ga dac biet", edited.getName());
        assertEquals(48000, edited.getPrice());
        assertFalse(edited.isAvailable());

        // A sold-out item can no longer be ordered
        Cart cart = new Cart();
        cart.addItem(edited, 1);
        assertThrows(com.fooddelivery.exception.ItemNotFoundException.class,
                () -> orderService.placeOrder(customer, forCustomer, cart, null));
    }
}
