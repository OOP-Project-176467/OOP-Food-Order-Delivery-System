package com.fooddelivery.controller;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CustomerMainControllerTest {

    @Test
    void testFormatStarRating_ValidRatings_ShouldRenderStarsAndScore() {
        assertEquals("★★★★★ (5/5)", CustomerMainController.formatStarRating(5));
        assertEquals("★★★☆☆ (3/5)", CustomerMainController.formatStarRating(3));
        assertEquals("☆☆☆☆☆ (0/5)", CustomerMainController.formatStarRating(-1));
    }
}
