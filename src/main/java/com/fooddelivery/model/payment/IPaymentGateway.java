package com.fooddelivery.model.payment;

public interface IPaymentGateway {
    boolean processPayment(double amount);

    /** True if the money is only collected when the food is handed over (e.g. cash on delivery). */
    default boolean isPaidOnDelivery() {
        return false;
    }
}
