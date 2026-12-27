package com.fooddelivery.exception;

public class InvalidVoucherException extends FoodDeliveryException {
    public InvalidVoucherException() {
        super("Invalid or expired voucher!");
    }

    public InvalidVoucherException(String message) {
        super(message);
    }
    public InvalidVoucherException(String message, Throwable cause) {
        super(message, cause);
    }
}
