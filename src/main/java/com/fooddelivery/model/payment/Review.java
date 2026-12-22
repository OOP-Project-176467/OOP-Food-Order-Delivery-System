package com.fooddelivery.model.payment;

import java.time.LocalDateTime;

public class Review {
    private static int reviewCount = 0;

    private final String reviewId;
    private int rating;
    private String comment;
    private final LocalDateTime createdAt;

    public Review(int rating, String comment) {
        validateRating(rating);
        this.reviewId = "REV_" + (++reviewCount);
        this.rating = rating;
        this.comment = (comment == null) ? "" : comment.trim();
        this.createdAt = LocalDateTime.now();
    }

    public Review(String reviewId, int rating, String comment) {
        if (reviewId == null || reviewId.isBlank()) {
            throw new IllegalArgumentException("ReviewId must not be left blank.");
        }
        validateRating(rating);
        this.reviewId = reviewId;
        this.rating = rating;
        this.comment = (comment == null) ? "" : comment.trim();
        this.createdAt = LocalDateTime.now();
    }

    private void validateRating(int rating) {
        if (rating < 1 || rating > 5) {
            throw new IllegalArgumentException("Rating must lie between 1 and 5.");
        }
    }

    static void resetReviewCount() {
        reviewCount = 0;
    }

    public String getReviewId() {
        return reviewId;
    }

    public int getRating() {
        return rating;
    }

    public void setRating(int rating) {
        validateRating(rating);
        this.rating = rating;
    }

    public String getComment() {
        return comment;
    }

    public void setComment(String comment) {
        this.comment = (comment == null) ? "" : comment.trim();
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    @Override
    public String toString() {
        return "Review{" +
                "reviewId='" + reviewId + '\'' +
                ", rating=" + rating +
                ", comment='" + comment + '\'' +
                ", createdAt=" + createdAt +
                '}';
    }
}