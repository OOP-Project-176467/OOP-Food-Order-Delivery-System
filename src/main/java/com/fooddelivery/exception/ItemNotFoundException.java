package com.fooddelivery.exception;

public class ItemNotFoundException extends FoodDeliveryException {
    public ItemNotFoundException() {
        super("Requested item not found!");
    }

    public ItemNotFoundException(String message) {
        super(message);
    }

    public ItemNotFoundException(String message, Throwable cause) {
        super(message, cause);
    }
}
