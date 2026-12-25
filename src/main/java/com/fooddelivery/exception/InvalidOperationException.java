package com.fooddelivery.exception;

public class InvalidOperationException extends FoodDeliveryException {
    public InvalidOperationException() {
        super("This action is not allowed in the current state!");
    }

    public InvalidOperationException(String message) {
        super(message);
    }

    public InvalidOperationException(String message, Throwable cause) {
        super(message, cause);
    }
}
