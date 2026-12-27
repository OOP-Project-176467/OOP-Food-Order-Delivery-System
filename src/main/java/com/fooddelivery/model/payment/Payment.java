package com.fooddelivery.model.payment;

import java.time.LocalDateTime;
import java.util.Objects;

public class Payment {
    private static int paymentCount = 0;

    private final String paymentId;
    private double amount;
    private LocalDateTime paymentDate;
    private PaymentStatus status;

    public Payment(double amount) {
        validateAmount(amount);
        this.paymentId = nextPaymentId();
        this.amount = amount;
        this.paymentDate = LocalDateTime.now();
        this.status = PaymentStatus.PENDING;
    }

    public Payment(String paymentId, double amount) {
        if (paymentId == null || paymentId.isBlank()) {
            throw new IllegalArgumentException("PaymentId must not be left blank.");
        }
        validateAmount(amount);
        this.paymentId = paymentId;
        this.amount = amount;
        this.paymentDate = LocalDateTime.now();
        this.status = PaymentStatus.PENDING;
        syncPaymentCount(paymentId);
    }

    private Payment(String paymentId, double amount, LocalDateTime paymentDate, PaymentStatus status) {
        if (paymentId == null || paymentId.isBlank()) {
            throw new IllegalArgumentException("PaymentId must not be left blank.");
        }
        validateAmount(amount);
        this.paymentId = paymentId;
        this.amount = amount;
        this.paymentDate = paymentDate == null ? LocalDateTime.now() : paymentDate;
        this.status = status == null ? PaymentStatus.PENDING : status;
        syncPaymentCount(paymentId);
    }

    public static Payment reconstitute(String paymentId, double amount, LocalDateTime paymentDate, PaymentStatus status) {
        return new Payment(paymentId, amount, paymentDate, status);
    }

    private static void validateAmount(double amount) {
        if (amount < 0 || Double.isNaN(amount) || Double.isInfinite(amount)) {
            throw new IllegalArgumentException("Payment amount must not be negative.");
        }
    }

    private static synchronized String nextPaymentId() {
        return "PAY_" + (++paymentCount);
    }

    private static synchronized void syncPaymentCount(String paymentId) {
        if (paymentId != null && paymentId.startsWith("PAY_")) {
            try {
                paymentCount = Math.max(paymentCount, Integer.parseInt(paymentId.substring("PAY_".length())));
            } catch (NumberFormatException ignored) {
                // Non-numeric custom payment IDs leave counter unchanged.
            }
        }
    }

    public boolean makePayment(IPaymentGateway gateway) {
        if (gateway == null) {
            this.status = PaymentStatus.FAILED;
            throw new IllegalArgumentException("Payment gateway must not be null.");
        }
        boolean success = gateway.processPayment(this.amount);
        this.paymentDate = LocalDateTime.now();
        this.status = success ? PaymentStatus.COMPLETED : PaymentStatus.FAILED;
        return success;
    }

    static synchronized void resetPaymentCount() {
        paymentCount = 0;
    }

    public String getPaymentId() {
        return paymentId;
    }

    public double getAmount() {
        return amount;
    }

    public void setAmount(double amount) {
        validateAmount(amount);
        this.amount = amount;
    }

    public LocalDateTime getPaymentDate() {
        return paymentDate;
    }

    public PaymentStatus getStatus() {
        return status;
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (!(obj instanceof Payment other)) {
            return false;
        }
        return Objects.equals(this.paymentId, other.paymentId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(this.paymentId);
    }

    @Override
    public String toString() {
        return "Payment{" +
                "paymentId='" + paymentId + '\'' +
                ", amount=" + amount +
                ", paymentDate=" + paymentDate +
                ", status=" + status +
                '}';
    }
}
