package com.fooddelivery.exception;

public class InvalidInputException extends FoodDeliveryException {
    public InvalidInputException() {
        super("Invalid input data!");
    }

    public InvalidInputException(String message) {
        super(message);
    }

    public InvalidInputException(String message, Throwable cause) {
        super(message, cause);
    }
}
