package com.fooddelivery.service;

import com.fooddelivery.exception.EmptyCartException;
import com.fooddelivery.exception.InvalidQuantityException;
import com.fooddelivery.exception.ItemNotFoundException;
import com.fooddelivery.model.order.Cart;
import com.fooddelivery.model.order.CartItem;
import com.fooddelivery.model.restaurant.MenuItem;
import com.fooddelivery.model.restaurant.Restaurant;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Handles shopping cart operations, quantity parsing/validation, and multi-store item grouping.
 */
public class CartService {
    private final DataStore dataStore;

    public CartService() {
        this(DataStore.getInstance());
    }

    public CartService(DataStore dataStore) {
        if (dataStore == null) {
            throw new IllegalArgumentException("DataStore must not be null");
        }
        this.dataStore = dataStore;
    }

    public static int parseQuantity(String rawText) throws InvalidQuantityException {
        if (rawText == null || rawText.trim().isEmpty()) {
            throw new InvalidQuantityException("Please enter a valid positive integer quantity.");
        }
        try {
            return Integer.parseInt(rawText.trim());
        } catch (NumberFormatException e) {
            throw new InvalidQuantityException("Quantity must be a whole number.");
        }
    }

    public int addItemToCart(Restaurant restaurant, Cart cart, MenuItem selectedItem, String quantityText)
            throws InvalidQuantityException, ItemNotFoundException {
        if (restaurant == null || cart == null || selectedItem == null) {
            throw new IllegalArgumentException("Restaurant, cart, and menu item must not be null.");
        }
        int quantity = parseQuantity(quantityText);
        Restaurant currentRestaurant = this.dataStore.findRestaurantById(restaurant.getRestaurantId())
                .orElse(restaurant);
        MenuItem verified = currentRestaurant.getMenu().findItem(selectedItem.getItemId());
        if (!verified.isAvailable()) {
            throw new ItemNotFoundException(verified.getName() + " is currently unavailable.");
        }
        cart.addItem(verified, quantity);
        return quantity;
    }

    public void updateItemQuantity(Cart cart, String itemId, String quantityText)
            throws EmptyCartException, InvalidQuantityException, ItemNotFoundException {
        requireNonEmptyCart(cart);
        int newQuantity = parseQuantity(quantityText);
        cart.updateQuantity(itemId, newQuantity);
    }

    public void removeItem(Cart cart, String itemId) throws EmptyCartException, ItemNotFoundException {
        requireNonEmptyCart(cart);
        cart.removeItem(itemId);
    }

    public void clearCart(Cart cart) throws EmptyCartException {
        requireNonEmptyCart(cart);
        cart.clear();
    }

    public static int getTotalQuantity(Cart cart) {
        if (cart == null) {
            return 0;
        }
        int total = 0;
        for (CartItem item : cart.getItems()) {
            total += item.getQuantity();
        }
        return total;
    }

    public Restaurant findOwningRestaurant(String itemId) {
        return findOwningRestaurant(itemId, this.dataStore.getRestaurants());
    }

    public static Restaurant findOwningRestaurant(String itemId, List<Restaurant> restaurants) {
        if (itemId == null || restaurants == null) {
            return null;
        }
        for (Restaurant restaurant : restaurants) {
            try {
                restaurant.getMenu().findItem(itemId);
                return restaurant;
            } catch (ItemNotFoundException ignored) {
                // Continue searching other restaurants for the item's owner.
            }
        }
        return null;
    }

    public List<Restaurant> findRestaurantsInCart(Cart cart) {
        return findRestaurantsInCart(cart, this.dataStore.getRestaurants());
    }

    public static List<Restaurant> findRestaurantsInCart(Cart cart, List<Restaurant> restaurants) {
        if (cart == null || cart.isEmpty() || restaurants == null || restaurants.isEmpty()) {
            return List.of();
        }
        Map<String, Restaurant> ordered = new LinkedHashMap<>();
        for (CartItem cartItem : cart.getItems()) {
            Restaurant owner = findOwningRestaurant(cartItem.getMenuItem().getItemId(), restaurants);
            if (owner != null) {
                ordered.putIfAbsent(owner.getRestaurantId(), owner);
            }
        }
        return new ArrayList<>(ordered.values());
    }

    public Map<Restaurant, List<CartItem>> groupItemsByRestaurant(Cart cart) throws ItemNotFoundException {
        return groupItemsByRestaurant(cart, this.dataStore.getRestaurants());
    }

    public static Map<Restaurant, List<CartItem>> groupItemsByRestaurant(Cart cart, List<Restaurant> restaurants)
            throws ItemNotFoundException {
        Map<Restaurant, List<CartItem>> grouped = new LinkedHashMap<>();
        if (cart == null || cart.isEmpty()) {
            return grouped;
        }
        for (CartItem cartItem : cart.getItems()) {
            Restaurant owner = findOwningRestaurant(cartItem.getMenuItem().getItemId(), restaurants);
            if (owner == null) {
                throw new ItemNotFoundException(
                        "Restaurant for item \"" + cartItem.getMenuItem().getName() + "\" could not be found."
                );
            }
            grouped.computeIfAbsent(owner, key -> new ArrayList<>()).add(cartItem);
        }
        return grouped;
    }

    public Restaurant resolveCartRestaurant(Cart cart, Restaurant sessionRestaurant) {
        return resolveCartRestaurant(cart, sessionRestaurant, this.dataStore.getRestaurants());
    }

    public static Restaurant resolveCartRestaurant(
            Cart cart,
            Restaurant sessionRestaurant,
            List<Restaurant> restaurants
    ) {
        if (cart == null || cart.isEmpty()) {
            return sessionRestaurant;
        }
        if (sessionRestaurant != null) {
            return sessionRestaurant;
        }
        if (restaurants == null) {
            return null;
        }
        String firstItemId = cart.getItems().get(0).getMenuItem().getItemId();
        return findOwningRestaurant(firstItemId, restaurants);
    }

    private static void requireNonEmptyCart(Cart cart) throws EmptyCartException {
        if (cart == null || cart.isEmpty()) {
            throw new EmptyCartException();
        }
    }
}
