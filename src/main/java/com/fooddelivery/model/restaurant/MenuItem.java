package com.fooddelivery.model.restaurant;

import java.util.Objects;

public class MenuItem {
    private final String itemId;
    private String name;
    private String description;
    private double price;
    private boolean isAvailable;

    public MenuItem(String itemId, String name, String description, double price) {
        this(itemId, name, description, price, true);
    }

    public MenuItem(String itemId, String name, String description, double price, boolean isAvailable) {
        if (itemId == null || itemId.isBlank()) {
            throw new IllegalArgumentException("Item ID must not be blank");
        }
        validatePrice(price);
        this.itemId = itemId;
        this.name = validateName(name);
        this.description = description == null ? "" : description;
        this.price = price;
        this.isAvailable = isAvailable;
    }

    private static String validateName(String name) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Item name must not be blank");
        }
        return name;
    }

    private static void validatePrice(double price) {
        if (price < 0 || Double.isNaN(price) || Double.isInfinite(price)) {
            throw new IllegalArgumentException("Price must be a non-negative finite number");
        }
    }

    public String getItemId() { return this.itemId; }

    public String getName() { return this.name; }
    public void setName(String name) { this.name = validateName(name); }

    public String getDescription() { return this.description; }
    public void setDescription(String description) { this.description = description == null ? "" : description; }

    public double getPrice() { return this.price; }
    public void setPrice(double price) {
        validatePrice(price);
        this.price = price;
    }

    public boolean isAvailable() { return this.isAvailable; }
    public void setAvailable(boolean isAvailable) { this.isAvailable = isAvailable; }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (!(obj instanceof MenuItem other)) {
            return false;
        }
        return Objects.equals(this.itemId, other.itemId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(this.itemId);
    }

    @Override
    public String toString() {
        return itemId + " - " + name + " (" + price + ")" + (isAvailable ? "" : " [unavailable]");
    }
}
