package com.fooddelivery.controller;

import com.fooddelivery.model.order.Order;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class OrderTrackingControllerTest {

    @Test
    void testProgressIndex_ConfirmedOrder_ShouldCountAsPlaced() {
        assertEquals(0, OrderTrackingController.progressIndex(Order.STATUS_CONFIRMED));
        assertEquals(0, OrderTrackingController.progressIndex(Order.STATUS_PENDING));
    }

    @Test
    void testProgressIndex_EachStep_ShouldFollowDeliveryOrder() {
        assertEquals(2, OrderTrackingController.progressIndex(Order.STATUS_READY));
        assertEquals(4, OrderTrackingController.progressIndex(Order.STATUS_DELIVERED));
        assertEquals(-1, OrderTrackingController.progressIndex(Order.STATUS_CANCELLED));
    }
}
