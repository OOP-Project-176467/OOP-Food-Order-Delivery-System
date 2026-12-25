package com.fooddelivery.model.payment;

/**
 * Cash on delivery: the payment stays pending until the driver collects the money from the customer.
 */
public class CashOnDeliveryGateway implements IPaymentGateway {
    @Override
    public boolean processPayment(double amount) {
        return amount >= 0;
    }

    @Override
    public boolean isPaidOnDelivery() {
        return true;
    }
}
