package com.fooddelivery.model.restaurant;

public class Restaurant {
    private final String restaurantId;
    private String name;
    private String address;
    private float rating;
    private final Menu menu;

    public Restaurant(String restaurantId, String name, String address) {
        this.restaurantId = restaurantId;
        this.name = name;
        this.address = address;
        this.rating = 0f;
        this.menu = new Menu("MENU_" + restaurantId);
    }

    public String getRestaurantId() { return this.restaurantId; }

    public String getName() { return this.name; }
    public void setName(String name) { this.name = name; }

    public String getAddress() { return this.address; }
    public void setAddress(String address) { this.address = address; }

    public float getRating() { return this.rating; }
    public void setRating(float rating) { this.rating = rating; }

    public Menu getMenu() { return this.menu; }

    @Override
    public String toString() {
        return restaurantId + " - " + name + " (" + address + ")";
    }
}
