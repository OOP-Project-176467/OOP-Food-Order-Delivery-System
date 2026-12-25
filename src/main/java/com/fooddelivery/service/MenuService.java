package com.fooddelivery.service;

import com.fooddelivery.exception.InvalidInputException;
import com.fooddelivery.exception.InvalidOperationException;
import com.fooddelivery.exception.ItemNotFoundException;
import com.fooddelivery.model.restaurant.MenuItem;
import com.fooddelivery.model.restaurant.Restaurant;
import com.fooddelivery.model.user.RestaurantStaff;

/**
 * Menu management used by restaurant staff: validates input and changes the restaurant's menu in place,
 * so every screen that reads the menu from {@link DataStore} sees the new data.
 */
public class MenuService {
    private final DataStore dataStore;

    public MenuService() {
        this(DataStore.getInstance());
    }

    public MenuService(DataStore dataStore) {
        if (dataStore == null) {
            throw new IllegalArgumentException("DataStore must not be null");
        }
        this.dataStore = dataStore;
    }

    /** Returns the restaurant a staff member works at, or {@code null} if none is assigned. */
    public Restaurant findRestaurantOf(RestaurantStaff staff) {
        if (staff == null || !staff.hasRestaurant()) {
            return null;
        }
        return this.dataStore.findRestaurantById(staff.getRestaurantId()).orElse(null);
    }

    public void assignRestaurant(RestaurantStaff staff, Restaurant restaurant) throws InvalidOperationException {
        if (staff == null || restaurant == null) {
            throw new IllegalArgumentException("Staff and restaurant must not be null");
        }
        if (findRestaurantOf(staff) != null) {
            throw new InvalidOperationException("You are already working at another restaurant");
        }
        staff.setRestaurantId(restaurant.getRestaurantId());
        this.dataStore.updateUser(staff);
    }

    public MenuItem addMenuItem(Restaurant restaurant, String name, String description, String priceText,
                                boolean available) throws InvalidInputException {
        requireRestaurant(restaurant);
        String validName = validateName(name);
        double price = parsePrice(priceText);
        MenuItem item = new MenuItem(this.dataStore.nextMenuItemId(), validName, normalize(description), price, available);
        try {
            this.dataStore.saveMenuItem(restaurant.getRestaurantId(), item);
        } catch (ItemNotFoundException e) {
            throw new IllegalArgumentException(e.getMessage(), e);
        }
        return item;
    }

    public MenuItem updateMenuItem(Restaurant restaurant, String itemId, String name, String description,
                                   String priceText, boolean available)
            throws InvalidInputException, ItemNotFoundException {
        requireRestaurant(restaurant);
        MenuItem item = restaurant.getMenu().findItem(itemId);
        String validName = validateName(name);
        double price = parsePrice(priceText);
        item.setName(validName);
        item.setDescription(normalize(description));
        item.setPrice(price);
        item.setAvailable(available);
        this.dataStore.saveMenuItem(restaurant.getRestaurantId(), item);
        return item;
    }

    public void removeMenuItem(Restaurant restaurant, String itemId) throws ItemNotFoundException {
        requireRestaurant(restaurant);
        this.dataStore.deleteMenuItem(restaurant.getRestaurantId(), itemId);
    }

    static String validateName(String name) throws InvalidInputException {
        if (name == null || name.isBlank()) {
            throw new InvalidInputException("Item name must not be empty");
        }
        return name.trim();
    }

    static double parsePrice(String priceText) throws InvalidInputException {
        if (priceText == null || priceText.isBlank()) {
            throw new InvalidInputException("Price must not be empty");
        }
        double price;
        try {
            price = Double.parseDouble(priceText.trim().replace(",", ""));
        } catch (NumberFormatException e) {
            throw new InvalidInputException("Price must be a number", e);
        }
        if (Double.isNaN(price) || Double.isInfinite(price)) {
            throw new InvalidInputException("Price must be a number");
        }
        if (price < 0) {
            throw new InvalidInputException("Price must not be negative");
        }
        return price;
    }

    private static String normalize(String text) {
        return text == null ? "" : text.trim();
    }

    private void requireRestaurant(Restaurant restaurant) {
        if (restaurant == null) {
            throw new IllegalArgumentException("Restaurant must not be null");
        }
    }
}
