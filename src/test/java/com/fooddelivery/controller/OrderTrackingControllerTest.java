package com.fooddelivery.controller;

import com.fooddelivery.model.order.OrderStatus;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class OrderTrackingControllerTest {

    @Test
    void testProgressIndex_ConfirmedOrder_ShouldCountAsPlaced() {
        assertEquals(0, OrderTrackingController.progressIndex(OrderStatus.CONFIRMED));
        assertEquals(0, OrderTrackingController.progressIndex(OrderStatus.PENDING));
    }

    @Test
    void testProgressIndex_EachStep_ShouldFollowDeliveryOrder() {
        assertEquals(1, OrderTrackingController.progressIndex(OrderStatus.PREPARING));
        assertEquals(1, OrderTrackingController.progressIndex(OrderStatus.COOKED));
        assertEquals(2, OrderTrackingController.progressIndex(OrderStatus.WAITING_FOR_DRIVER));
        assertEquals(4, OrderTrackingController.progressIndex(OrderStatus.DELIVERED));
        assertEquals(-1, OrderTrackingController.progressIndex(OrderStatus.CANCELLED));
    }
}
