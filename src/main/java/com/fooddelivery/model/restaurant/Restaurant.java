package com.fooddelivery.model.restaurant;

import java.util.Objects;

public class Restaurant {
    private final String restaurantId;
    private String name;
    private String address;
    private float rating;
    private final Menu menu;

    public Restaurant(String restaurantId, String name, String address) {
        if (restaurantId == null || restaurantId.isBlank()) {
            throw new IllegalArgumentException("Restaurant ID must not be blank");
        }
        this.restaurantId = restaurantId;
        this.name = validateNonBlank(name, "Restaurant name");
        this.address = validateNonBlank(address, "Restaurant address");
        this.rating = 0f;
        this.menu = new Menu("MENU_" + restaurantId);
    }

    private static String validateNonBlank(String value, String fieldName) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(fieldName + " must not be blank");
        }
        return value;
    }

    public String getRestaurantId() { return this.restaurantId; }

    public String getName() { return this.name; }
    public void setName(String name) { this.name = validateNonBlank(name, "Restaurant name"); }

    public String getAddress() { return this.address; }
    public void setAddress(String address) { this.address = validateNonBlank(address, "Restaurant address"); }

    public float getRating() { return this.rating; }
    public void setRating(float rating) {
        if (Float.isNaN(rating) || rating < 0f || rating > 5f) {
            throw new IllegalArgumentException("Rating must be between 0.0 and 5.0");
        }
        this.rating = rating;
    }

    public Menu getMenu() { return this.menu; }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (!(obj instanceof Restaurant other)) {
            return false;
        }
        return Objects.equals(this.restaurantId, other.restaurantId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(this.restaurantId);
    }

    @Override
    public String toString() {
        return restaurantId + " - " + name + " (" + address + ")";
    }
}
