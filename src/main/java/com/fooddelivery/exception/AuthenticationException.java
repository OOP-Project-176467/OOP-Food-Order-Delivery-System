package com.fooddelivery.exception;

public class AuthenticationException extends FoodDeliveryException {
    public AuthenticationException() {
        super("Invalid username or password!");
    }

    public AuthenticationException(String message) {
        super(message);
    }

    public AuthenticationException(String message, Throwable cause) {
        super(message, cause);
    }
}
