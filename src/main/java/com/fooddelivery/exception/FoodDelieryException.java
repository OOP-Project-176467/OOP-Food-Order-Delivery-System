package com.fooddelivery.exception;

public class FoodDelieryException extends Exception {
    public FoodDelieryException(String message) {
        super(message);
    }

    public FoodDelieryException(String message, Throwable cause) {
        super(message, cause);
    }
}
