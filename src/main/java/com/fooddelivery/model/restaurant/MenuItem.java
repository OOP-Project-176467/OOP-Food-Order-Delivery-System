package com.fooddelivery.model.restaurant;

public class MenuItem {
    private String itemId;
    private String name;
    private String description;
    private double price;
    private boolean isAvailable;

    public MenuItem(String itemId, String name, String description, double price) {
        this(itemId, name, description, price, true);
    }

    public MenuItem(String itemId, String name, String description, double price, boolean isAvailable) {
        validatePrice(price);
        this.itemId = itemId;
        this.name = name;
        this.description = description;
        this.price = price;
        this.isAvailable = isAvailable;
    }

    private static void validatePrice(double price) {
        if (price < 0 || Double.isNaN(price)) {
            throw new IllegalArgumentException("Price must not be negative");
        }
    }

    public String getItemId() { return this.itemId; }

    public String getName() { return this.name; }
    public void setName(String name) { this.name = name; }

    public String getDescription() { return this.description; }
    public void setDescription(String description) { this.description = description; }

    public double getPrice() { return this.price; }
    public void setPrice(double price) {
        validatePrice(price);
        this.price = price;
    }

    public boolean isAvailable() { return this.isAvailable; }
    public void setAvailable(boolean isAvailable) { this.isAvailable = isAvailable; }

    @Override
    public String toString() {
        return itemId + " - " + name + " (" + price + ")" + (isAvailable ? "" : " [unavailable]");
    }
}
