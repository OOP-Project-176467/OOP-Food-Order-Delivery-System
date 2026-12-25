package com.fooddelivery.service;

import com.fooddelivery.exception.InvalidInputException;
import com.fooddelivery.exception.InvalidOperationException;
import com.fooddelivery.exception.ItemNotFoundException;
import com.fooddelivery.model.order.Order;
import com.fooddelivery.model.restaurant.MenuItem;
import com.fooddelivery.model.restaurant.Restaurant;
import com.fooddelivery.model.user.RestaurantStaff;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Restaurant and menu operations: browsing/searching menus for customers and managing menus for staff.
 */
public class MenuService {
    /** Thousands grouped by one separator, with an optional decimal part after the other: 45.000 / 1,250,000.50 */
    private static final Pattern GROUPED_PRICE =
            Pattern.compile("-?\\d{1,3}(?:(?:\\.\\d{3})+(?:,\\d{1,2})?|(?:,\\d{3})+(?:\\.\\d{1,2})?)");
    /** No grouping, with an optional decimal part: 45000 / 45000.5 / 45000,5 */
    private static final Pattern PLAIN_PRICE = Pattern.compile("-?\\d+(?:[.,]\\d{1,2})?");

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
        restaurant.getMenu().addItem(item);
        this.dataStore.persistMenuItem(restaurant, item);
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
        this.dataStore.persistMenuItem(restaurant, item);
        return item;
    }

    public void removeMenuItem(Restaurant restaurant, String itemId) throws ItemNotFoundException {
        requireRestaurant(restaurant);
        restaurant.getMenu().removeItem(itemId);
        this.dataStore.persistMenuItemDeletion(itemId);
    }

    public List<Restaurant> searchRestaurants(String keyword) {
        return filterRestaurants(this.dataStore.getRestaurants(), keyword);
    }

    public List<Order> getReviewedOrders(String restaurantId) {
        return this.dataStore.findReviewedOrdersByRestaurant(restaurantId);
    }

    public double calculateAverageRating(Restaurant restaurant, List<Order> reviewedOrders) {
        double fallback = restaurant == null ? 0.0 : restaurant.getRating();
        if (reviewedOrders == null || reviewedOrders.isEmpty()) {
            return fallback;
        }
        return reviewedOrders.stream()
                .filter(order -> order.getReview() != null)
                .mapToInt(order -> order.getReview().getRating())
                .average()
                .orElse(fallback);
    }

    public static List<Restaurant> filterRestaurants(List<Restaurant> restaurants, String keyword) {
        if (restaurants == null) {
            return List.of();
        }
        if (keyword == null || keyword.trim().isEmpty()) {
            return new ArrayList<>(restaurants);
        }
        String query = keyword.trim().toLowerCase(Locale.ROOT);
        List<Restaurant> matches = new ArrayList<>();
        for (Restaurant restaurant : restaurants) {
            if (containsIgnoreCase(restaurant.getName(), query)
                    || containsIgnoreCase(restaurant.getAddress(), query)
                    || hasMatchingMenuItem(restaurant, query)) {
                matches.add(restaurant);
            }
        }
        return matches;
    }

    public static List<MenuItem> filterMenuItems(List<MenuItem> items, String keyword) {
        if (items == null) {
            return List.of();
        }
        if (keyword == null || keyword.trim().isEmpty()) {
            return new ArrayList<>(items);
        }
        String query = keyword.trim().toLowerCase(Locale.ROOT);
        List<MenuItem> matches = new ArrayList<>();
        for (MenuItem item : items) {
            if (containsIgnoreCase(item.getName(), query) || containsIgnoreCase(item.getDescription(), query)) {
                matches.add(item);
            }
        }
        return matches;
    }

    private static boolean hasMatchingMenuItem(Restaurant restaurant, String query) {
        for (MenuItem item : restaurant.getMenu().getItems()) {
            if (containsIgnoreCase(item.getName(), query) || containsIgnoreCase(item.getDescription(), query)) {
                return true;
            }
        }
        return false;
    }

    private static boolean containsIgnoreCase(String value, String lowerQuery) {
        return value != null && value.toLowerCase(Locale.ROOT).contains(lowerQuery);
    }

    static String validateName(String name) throws InvalidInputException {
        if (name == null || name.isBlank()) {
            throw new InvalidInputException("Item name must not be empty");
        }
        return name.trim();
    }

    /** Parses a VND price. Both "45.000" (Vietnamese style) and "45,000" mean forty-five thousand. */
    static double parsePrice(String priceText) throws InvalidInputException {
        if (priceText == null || priceText.isBlank()) {
            throw new InvalidInputException("Price must not be empty");
        }
        String text = priceText.trim();
        String normalized;
        if (GROUPED_PRICE.matcher(text).matches()) {
            boolean dotGroups = text.replaceAll("[^.,]", "").startsWith(".");
            normalized = dotGroups ? text.replace(".", "").replace(',', '.') : text.replace(",", "");
        } else if (PLAIN_PRICE.matcher(text).matches()) {
            normalized = text.replace(',', '.');
        } else {
            throw new InvalidInputException("Price must be a number, e.g. 45000 or 45.000");
        }
        double price = Double.parseDouble(normalized);
        if (Double.isInfinite(price)) {
            throw new InvalidInputException("Price is too large");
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
