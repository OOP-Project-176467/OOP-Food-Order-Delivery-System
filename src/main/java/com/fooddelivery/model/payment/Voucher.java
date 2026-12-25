package com.fooddelivery.model.payment;

import java.time.LocalDate;
import java.util.Objects;

public class Voucher {
    private String code;
    private double discountAmount;
    private LocalDate expiryDate;

    public Voucher(String code, double discountAmount, LocalDate expiryDate) {
        if (code == null || code.isBlank()) {
            throw new IllegalArgumentException("Voucher must not be left blank.");
        }
        if (discountAmount < 0 || Double.isNaN(discountAmount) || Double.isInfinite(discountAmount)) {
            throw new IllegalArgumentException("Discount amount must be a non-negative finite number.");
        }
        if (expiryDate == null) {
            throw new IllegalArgumentException("Expiry date must not be null.");
        }
        this.code = code.trim().toUpperCase();
        this.discountAmount = discountAmount;
        this.expiryDate = expiryDate;
    }

    public boolean isValid() {
        return discountAmount > 0 && !LocalDate.now().isAfter(expiryDate);
    }

    public String getCode() {
        return code;
    }

    public void setCode(String code) {
        if (code == null || code.isBlank()) {
            throw new IllegalArgumentException("Voucher must not be left blank.");
        }
        this.code = code.trim().toUpperCase();
    }

    public double getDiscountAmount() {
        return discountAmount;
    }

    public void setDiscountAmount(double discountAmount) {
        if (discountAmount < 0 || Double.isNaN(discountAmount) || Double.isInfinite(discountAmount)) {
            throw new IllegalArgumentException("Discount amount must be a non-negative finite number.");
        }
        this.discountAmount = discountAmount;
    }

    public LocalDate getExpiryDate() {
        return expiryDate;
    }

    public void setExpiryDate(LocalDate expiryDate) {
        if (expiryDate == null) {
            throw new IllegalArgumentException("Expiry date must not be null.");
        }
        this.expiryDate = expiryDate;
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (!(obj instanceof Voucher other)) {
            return false;
        }
        return Objects.equals(this.code, other.code);
    }

    @Override
    public int hashCode() {
        return Objects.hash(this.code);
    }

    @Override
    public String toString() {
        return "Voucher{" +
                "code='" + code + '\'' +
                ", discountAmount=" + discountAmount +
                ", expiryDate=" + expiryDate +
                '}';
    }
}