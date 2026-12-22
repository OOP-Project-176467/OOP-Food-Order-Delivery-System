package com.fooddelivery.model.payment;

public interface IPaymentGateway {
    boolean processPayment(double amount);
}
