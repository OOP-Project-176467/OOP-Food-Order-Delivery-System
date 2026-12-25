package com.fooddelivery.model.order;

import com.fooddelivery.model.restaurant.MenuItem;

public class OrderItem {
    private final MenuItem menuItem;
    private final String itemName;
    private final int quantity;
    private final double unitPrice;

    public OrderItem(MenuItem menuItem, int quantity, double unitPrice) {
        this(menuItem, quantity, unitPrice, null);
    }

    public OrderItem(MenuItem menuItem, int quantity, double unitPrice, String itemName) {
        if (menuItem == null) {
            throw new IllegalArgumentException("Menu item must not be null");
        }
        if (quantity <= 0) {
            throw new IllegalArgumentException("Quantity must be greater than zero");
        }
        if (unitPrice < 0) {
            throw new IllegalArgumentException("Unit price must not be negative");
        }
        this.menuItem = menuItem;
        this.itemName = (itemName == null || itemName.isBlank()) ? menuItem.getName() : itemName;
        this.quantity = quantity;
        this.unitPrice = unitPrice;
    }

    public static OrderItem fromCartItem(CartItem cartItem) {
        return new OrderItem(cartItem.getMenuItem(), cartItem.getQuantity(), cartItem.getMenuItem().getPrice());
    }

    public MenuItem getMenuItem() { return this.menuItem; }
    public String getItemName() { return this.itemName; }
    public int getQuantity() { return this.quantity; }
    public double getUnitPrice() { return this.unitPrice; }

    public double getSubtotal() {
        return this.unitPrice * this.quantity;
    }
}
