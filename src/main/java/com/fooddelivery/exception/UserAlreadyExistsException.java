package com.fooddelivery.exception;

public class UserAlreadyExistsException extends FoodDelieryException {
    public UserAlreadyExistsException() {
        super("Username is already taken!");
    }

    public UserAlreadyExistsException(String message) {
        super(message);
    }

    public UserAlreadyExistsException(String message, Throwable cause) {
        super(message, cause);
    }
}
