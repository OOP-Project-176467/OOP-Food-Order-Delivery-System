package com.fooddelivery.exception;

public class EmptyCartException extends FoodDeliveryException {

    public EmptyCartException() {
        super("Cart is currently empty, can not process this action!");
    }

    public EmptyCartException(String message) {
        super(message);
    }

    public EmptyCartException(String message, Throwable cause) {
        super(message, cause);
    }
}

