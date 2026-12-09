package com.fooddelivery.exception;

public class InvalidQuantityException extends FoodDelieryException {
    public InvalidQuantityException() {
        super("The quantity of meals must be greater than zero");
    }

    public InvalidQuantityException(String message) {
        super(message);
    }

    public InvalidQuantityException(String message, Throwable cause) {
        super(message, cause);
    }
}
