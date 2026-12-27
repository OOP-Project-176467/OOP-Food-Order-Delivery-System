package com.fooddelivery.model.payment;

public class ExternalPaymentGateway implements IPaymentGateway {
    private String gatewayName;

    public ExternalPaymentGateway() {
        this("DefaultGateway");
    }

    public ExternalPaymentGateway(String gatewayName) { this.gatewayName = (gatewayName == null || gatewayName.isBlank()) ? "DefaultGateway" : gatewayName; }

    @Override
    public boolean processPayment(double amount) {
        if (amount < 0) return false;

        //Simulation, successful payment
        return true;
    }

    public String getGatewayName() {
        return gatewayName;
    }

    public void setGatewayName(String gatewayName) {
        if (gatewayName != null && !gatewayName.isBlank()) {
            this.gatewayName = gatewayName;
        }
    }
}
