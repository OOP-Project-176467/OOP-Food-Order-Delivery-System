package com.fooddelivery.model.payment;
import java.time.LocalDateTime;

public class Payment {
    public static final String STATUS_PENDING = "PENDING";
    public static final String STATUS_COMPLETED = "COMPLETED";
    public static final String STATUS_FAILED = "FAILED";
    public static final String STATUS_REFUNDED = "REFUNDED";

    private static int paymentCount = 0;

    private final String paymentId;
    private double amount;
    private LocalDateTime paymentDate;
    private String status;

    public Payment(double amount) {
        if (amount < 0) {
            throw new IllegalArgumentException("Payment amount must not be negative.");
        }
        this.paymentId = "PAY_" + (++paymentCount);
        this.amount = amount;
        this.paymentDate = LocalDateTime.now();
        this.status = STATUS_PENDING;
    }

    public Payment(String paymentId, double amount) {
        if (paymentId == null || paymentId.isBlank()) {
            throw new IllegalArgumentException("PaymentId must not be left blank.");
        }
        if (amount < 0) {
            throw new IllegalArgumentException("Payment amount must not be negative.");
        }
        this.paymentId = paymentId;
        this.amount = amount;
        this.paymentDate = LocalDateTime.now();
        this.status = STATUS_PENDING;
        syncPaymentCount(paymentId);
    }

    private Payment(String paymentId, double amount, LocalDateTime paymentDate, String status) {
        if (paymentId == null || paymentId.isBlank()) {
            throw new IllegalArgumentException("PaymentId must not be left blank.");
        }
        if (amount < 0) {
            throw new IllegalArgumentException("Payment amount must not be negative.");
        }
        this.paymentId = paymentId;
        this.amount = amount;
        this.paymentDate = paymentDate == null ? LocalDateTime.now() : paymentDate;
        this.status = (status == null || status.isBlank()) ? STATUS_PENDING : status;
        syncPaymentCount(paymentId);
    }

    public static Payment reconstitute(String paymentId, double amount, LocalDateTime paymentDate, String status) {
        return new Payment(paymentId, amount, paymentDate, status);
    }

    private static void syncPaymentCount(String paymentId) {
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
            this.status = STATUS_FAILED;
            throw new IllegalArgumentException("Payment gateway must not be null.");
        }
        boolean success = gateway.processPayment(this.amount);
        this.paymentDate = LocalDateTime.now();
        this.status = success ? STATUS_COMPLETED : STATUS_FAILED;
        return success;
    }

    /** Returns the money of a completed payment to the customer (COMPLETED -> REFUNDED). */
    public void refund() {
        if (!STATUS_COMPLETED.equals(this.status)) {
            throw new IllegalStateException("Only completed payments can be refunded (current status: "
                    + this.status + ")");
        }
        this.status = STATUS_REFUNDED;
    }

    static void resetPaymentCount() {
        paymentCount = 0;
    }

    public String getPaymentId() {
        return paymentId;
    }

    public double getAmount() {
        return amount;
    }

    public void setAmount(double amount) {
        if (amount < 0) {
            throw new IllegalArgumentException("Payment amount must not be negative.");
        }
        this.amount = amount;
    }

    public LocalDateTime getPaymentDate() {
        return paymentDate;
    }

    public String getStatus() {
        return status;
    }

    @Override
    public String toString() {
        return "Payment{" +
                "paymentId='" + paymentId + '\'' +
                ", amount=" + amount +
                ", paymentDate=" + paymentDate +
                ", status='" + status + '\'' +
                '}';
    }
}
