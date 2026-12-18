package com.fooddelivery.controller;

import com.fooddelivery.model.order.Order;
import com.fooddelivery.model.order.OrderItem;
import com.fooddelivery.model.restaurant.MenuItem;
import com.fooddelivery.model.restaurant.Restaurant;
import com.fooddelivery.model.user.Customer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class StaffControllerTest {
    private Order order;

    @BeforeEach
    void setUp() {
        Restaurant restaurant = new Restaurant("RES_1", "Pho", "Addr");
        MenuItem pho = new MenuItem("ITEM_1", "Pho bo", "", 45000);
        Customer customer = new Customer("c", "h", "c@x.com", "0901", "Addr");
        order = new Order(customer, restaurant, "Addr", List.of(new OrderItem(pho, 1, 45000)));
    }

    @Test
    void testMatchesFilter_NewPendingOrder_ShouldMatchNewAndActive() {
        assertTrue(StaffController.matchesFilter(order, StaffController.FILTER_NEW));
        assertTrue(StaffController.matchesFilter(order, StaffController.FILTER_ACTIVE));
        assertFalse(StaffController.matchesFilter(order, StaffController.FILTER_DONE));
    }

    @Test
    void testMatchesFilter_PreparingOrder_ShouldNotBeNew() {
        order.updateStatus(Order.STATUS_PREPARING);

        assertFalse(StaffController.matchesFilter(order, StaffController.FILTER_NEW));
        assertTrue(StaffController.matchesFilter(order, StaffController.FILTER_PREPARING));
    }

    @Test
    void testMatchesFilter_CancelledOrder_ShouldOnlyMatchDoneAndAll() {
        order.updateStatus(Order.STATUS_CANCELLED);

        assertFalse(StaffController.matchesFilter(order, StaffController.FILTER_ACTIVE));
        assertTrue(StaffController.matchesFilter(order, StaffController.FILTER_DONE));
        assertTrue(StaffController.matchesFilter(order, StaffController.FILTER_ALL));
    }
}
