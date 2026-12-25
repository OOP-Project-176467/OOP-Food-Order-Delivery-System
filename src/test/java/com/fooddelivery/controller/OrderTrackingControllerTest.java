package com.fooddelivery.controller;

import com.fooddelivery.model.order.Order;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class OrderTrackingControllerTest {

    @Test
    void testValidateReviewInput_NoStarSelected_ShouldReturnError() {
        assertNotNull(OrderTrackingController.validateReviewInput(0, "Nice"));
    }

    @Test
    void testValidateReviewInput_RatingAboveFive_ShouldReturnError() {
        assertNotNull(OrderTrackingController.validateReviewInput(6, ""));
    }

    @Test
    void testValidateReviewInput_TooLongComment_ShouldReturnError() {
        String longComment = "a".repeat(OrderTrackingController.MAX_COMMENT_LENGTH + 1);

        assertNotNull(OrderTrackingController.validateReviewInput(5, longComment));
    }

    @Test
    void testValidateReviewInput_ValidRatingWithoutComment_ShouldReturnNull() {
        assertNull(OrderTrackingController.validateReviewInput(5, null));
        assertNull(OrderTrackingController.validateReviewInput(1, "   "));
    }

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
