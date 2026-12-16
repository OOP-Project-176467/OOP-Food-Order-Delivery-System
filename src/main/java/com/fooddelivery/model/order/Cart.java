package com.fooddelivery.model.order;

import com.fooddelivery.exception.InvalidQuantityException;
import com.fooddelivery.exception.ItemNotFoundException;
import com.fooddelivery.model.restaurant.MenuItem;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class Cart {
    private static int cartCount = 0;

    private final String cartId;
    private final List<CartItem> items = new ArrayList<>();

    public Cart() {
        this.cartId = "CART_" + (++cartCount);
    }

    public String getCartId() { return this.cartId; }

    public List<CartItem> getItems() { return Collections.unmodifiableList(this.items); }

    public boolean isEmpty() { return this.items.isEmpty(); }

    public void addItem(MenuItem item, int quantity) throws InvalidQuantityException {
        if (item == null) {
            throw new IllegalArgumentException("Menu item must not be null");
        }
        CartItem.validateQuantity(quantity);
        CartItem existing = find(item.getItemId());
        if (existing != null) {
            existing.setQuantity(existing.getQuantity() + quantity);
        } else {
            this.items.add(new CartItem(item, quantity));
        }
    }

    public void removeItem(String itemId) throws ItemNotFoundException {
        this.items.remove(require(itemId));
    }

    public void updateQuantity(String itemId, int quantity) throws ItemNotFoundException, InvalidQuantityException {
        require(itemId).setQuantity(quantity);
    }

    public double calculateTotal() {
        return this.items.stream().mapToDouble(CartItem::getSubtotal).sum();
    }

    public void clear() {
        this.items.clear();
    }

    private CartItem find(String itemId) {
        for (CartItem cartItem : this.items) {
            if (cartItem.getMenuItem().getItemId().equals(itemId)) {
                return cartItem;
            }
        }
        return null;
    }

    private CartItem require(String itemId) throws ItemNotFoundException {
        CartItem cartItem = find(itemId);
        if (cartItem == null) {
            throw new ItemNotFoundException("Item " + itemId + " is not in the cart");
        }
        return cartItem;
    }
}
