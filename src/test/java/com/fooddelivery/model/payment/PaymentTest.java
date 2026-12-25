package com.fooddelivery.model.payment;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PaymentTest {

    @BeforeEach
    void setUp() {
        Payment.resetPaymentCount();
    }

    @Test
    void testMakePayment_Success() {
        Payment payment = new Payment(150000);
        IPaymentGateway gateway = new ExternalPaymentGateway("VNPay");

        assertTrue(payment.makePayment(gateway));
        assertEquals("PAY_1", payment.getPaymentId());
        assertEquals(Payment.STATUS_COMPLETED, payment.getStatus());
        assertNotNull(payment.getPaymentDate());
    }


    @Test
    void testMakePayment_Success2() {
        Payment payment = new Payment(10000000);
        IPaymentGateway gateway = new ExternalPaymentGateway("Momo");

        assertTrue(payment.makePayment(gateway));
        assertEquals("PAY_1", payment.getPaymentId());
        assertEquals(Payment.STATUS_COMPLETED, payment.getStatus());
        assertNotNull(payment.getPaymentDate());
    }

    @Test
    void testMakePayment_FailedFromGateway() {
        Payment payment = new Payment(150000);
        IPaymentGateway failingGateway = amount -> false;

        assertFalse(payment.makePayment(failingGateway));
        assertEquals(Payment.STATUS_FAILED, payment.getStatus());
    }

    @Test
    void testMakePayment_ZeroAmount_ShouldSucceed() {
        Payment payment = new Payment(0);
        IPaymentGateway gateway = new ExternalPaymentGateway();

        assertTrue(payment.makePayment(gateway));
        assertEquals(Payment.STATUS_COMPLETED, payment.getStatus());
    }

    @Test
    void testMakePayment_NullGateway_ShouldThrowException() {
        Payment payment = new Payment(50000);

        assertThrows(IllegalArgumentException.class, () -> payment.makePayment(null));
        assertEquals(Payment.STATUS_FAILED, payment.getStatus());
    }

    @Test
    void testConstructor_NegativeAmount_ShouldThrowException() {
        assertThrows(IllegalArgumentException.class, () -> new Payment(-10000));
    }

    @Test
    void testRefund_CompletedPayment_ShouldBeRefunded() {
        Payment payment = new Payment(50000);
        payment.makePayment(new ExternalPaymentGateway());

        payment.refund();

        assertEquals(Payment.STATUS_REFUNDED, payment.getStatus());
        assertThrows(IllegalStateException.class, payment::refund);
    }

    @Test
    void testRefund_PendingPayment_ShouldThrowException() {
        Payment payment = new Payment(50000);

        assertThrows(IllegalStateException.class, payment::refund);
        assertEquals(Payment.STATUS_PENDING, payment.getStatus());
    }
}