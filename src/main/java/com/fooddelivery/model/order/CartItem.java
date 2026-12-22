package com.fooddelivery.model.order;

import com.fooddelivery.exception.InvalidQuantityException;
import com.fooddelivery.model.restaurant.MenuItem;

public class CartItem {
    private final MenuItem menuItem;
    private int quantity;

    public CartItem(MenuItem menuItem, int quantity) throws InvalidQuantityException {
        if (menuItem == null) {
            throw new IllegalArgumentException("Menu item must not be null");
        }
        validateQuantity(quantity);
        this.menuItem = menuItem;
        this.quantity = quantity;
    }

    static void validateQuantity(int quantity) throws InvalidQuantityException {
        if (quantity <= 0) {
            throw new InvalidQuantityException();
        }
    }

    public MenuItem getMenuItem() { return this.menuItem; }

    public int getQuantity() { return this.quantity; }
    public void setQuantity(int quantity) throws InvalidQuantityException {
        validateQuantity(quantity);
        this.quantity = quantity;
    }

    public double getSubtotal() {
        return this.menuItem.getPrice() * this.quantity;
    }
}
