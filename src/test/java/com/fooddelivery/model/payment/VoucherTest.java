package com.fooddelivery.model.payment;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

class VoucherTest {

    @Test
    void testIsValid_FutureExpiryDate_ReturnsTrue() {
        Voucher voucher = new Voucher("sale50", 50000, LocalDate.now().plusDays(5));

        assertEquals("SALE50", voucher.getCode());
        assertTrue(voucher.isValid());
    }

    @Test
    void testIsValid_ExpiresToday_ReturnsTrue() {
        Voucher voucher = new Voucher("TODAY20", 20000, LocalDate.now());

        assertTrue(voucher.isValid());
    }

    @Test
    void testIsValid_ExpiredDate_ReturnsFalse() {
        Voucher voucher = new Voucher("OLD10", 10000, LocalDate.now().minusDays(1));

        assertFalse(voucher.isValid());
    }

    @Test
    void testIsValid_ZeroDiscount_ReturnsFalse() {
        Voucher voucher = new Voucher("ZERO", 0, LocalDate.now().plusDays(3));

        assertFalse(voucher.isValid());
    }

    @Test
    void testConstructor_InvalidInputs_ShouldThrowException() {
        assertThrows(IllegalArgumentException.class,
                () -> new Voucher("  ", 10000, LocalDate.now().plusDays(1)));
        assertThrows(IllegalArgumentException.class,
                () -> new Voucher("NEG", -5000, LocalDate.now().plusDays(1)));
        assertThrows(IllegalArgumentException.class,
                () -> new Voucher("NULLDATE", 10000, null));
        assertThrows(IllegalArgumentException.class,
                () -> new Voucher("NAN", Double.NaN, LocalDate.now().plusDays(1)));
        assertThrows(IllegalArgumentException.class,
                () -> new Voucher("INF", Double.POSITIVE_INFINITY, LocalDate.now().plusDays(1)));

        Voucher valid = new Voucher("OK", 5000, LocalDate.now().plusDays(1));
        assertThrows(IllegalArgumentException.class, () -> valid.setDiscountAmount(Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> valid.setDiscountAmount(Double.POSITIVE_INFINITY));
    }
}