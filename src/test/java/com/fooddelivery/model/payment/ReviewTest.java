package com.fooddelivery.model.payment;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ReviewTest {

    @BeforeEach
    void setUp() {
        Review.resetReviewCount();
    }

    @Test
    void testCreateReview_ValidRating() {
        Review review = new Review(5, "Hoang dep trai, giao nhanh  ");

        assertEquals("REV_1", review.getReviewId());
        assertEquals(5, review.getRating());
        assertEquals("Hoang dep trai, giao nhanh", review.getComment());
        assertNotNull(review.getCreatedAt());
    }

    @Test
    void testCreateReview_RatingOutOfRange_ShouldThrowException() {
        assertThrows(IllegalArgumentException.class, () -> new Review(0, "Bad"));
        assertThrows(IllegalArgumentException.class, () -> new Review(6, "Very good"));
    }

    @Test
    void testSetRating_Invalid_ShouldThrowException() {
        Review review = new Review(4, "Fine, but still no good");

        assertThrows(IllegalArgumentException.class, () -> review.setRating(-1));
        assertEquals(4, review.getRating());
    }

    @Test
    void testCreateReview_NullComment_DefaultsToEmptyString() {
        Review review = new Review(3, null);

        assertEquals("", review.getComment());
    }
}