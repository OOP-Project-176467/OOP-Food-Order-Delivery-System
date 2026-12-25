package com.fooddelivery.model.order;

import com.fooddelivery.exception.InvalidVoucherException;
import com.fooddelivery.model.payment.Voucher;
import com.fooddelivery.model.restaurant.MenuItem;
import com.fooddelivery.model.restaurant.Restaurant;
import com.fooddelivery.model.user.Customer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class OrderTest {
    private Order order;

    @BeforeEach
    void setUp() {
        Customer customer = new Customer("customer", "hash", "c@mail.com", "0901000001", "Home");
        Restaurant restaurant = new Restaurant("RES_1", "Pho Ha Noi", "12 Ta Quang Buu");
        MenuItem pho = new MenuItem("ITEM_1", "Pho bo", "Beef noodle soup", 45000);
        order = new Order(customer, restaurant, "Home", List.of(new OrderItem(pho, 2, 45000)));
    }

    @Test
    void testConstructor_NewOrder_ShouldBePendingWithTotal() {
        assertTrue(order.getOrderId().matches("ORD_\\d+"));
        assertEquals(Order.STATUS_PENDING, order.getStatus());
        assertEquals(90000, order.getTotalAmount());
    }

    @Test
    void testConstructor_NoItems_ShouldThrowException() {
        Customer customer = new Customer("c", "h", "e", "p", "a");
        Restaurant restaurant = new Restaurant("RES_1", "Pho", "addr");

        assertThrows(IllegalArgumentException.class, () -> new Order(customer, restaurant, "Home", List.of()));
    }

    @Test
    void testApplyVoucher_ValidVoucher_ShouldReduceTotal() throws InvalidVoucherException {
        double total = order.applyVoucher(new Voucher("SALE", 10000, LocalDate.now().plusDays(1)));

        assertEquals(80000, total);
        assertEquals(10000, order.getDiscount());
    }

    @Test
    void testApplyVoucher_DiscountLargerThanSubtotal_ShouldNotGoBelowZero() throws InvalidVoucherException {
        order.applyVoucher(new Voucher("BIG", 500000, LocalDate.now().plusDays(1)));

        assertEquals(0, order.getTotalAmount());
    }

    @Test
    void testApplyVoucher_ExpiredVoucher_ShouldThrowInvalidVoucher() {
        Voucher expired = new Voucher("OLD", 10000, LocalDate.now().minusDays(1));

        assertThrows(InvalidVoucherException.class, () -> order.applyVoucher(expired));
        assertEquals(90000, order.getTotalAmount());
    }

    @Test
    void testApplyVoucher_SecondVoucher_ShouldThrowInvalidVoucher() throws InvalidVoucherException {
        order.applyVoucher(new Voucher("SALE", 10000, LocalDate.now().plusDays(1)));

        assertThrows(InvalidVoucherException.class,
                () -> order.applyVoucher(new Voucher("MORE", 5000, LocalDate.now().plusDays(1))));
    }

    @Test
    void testApplyVoucher_VoucherMutatedLater_ShouldPreserveOriginalSnapshotDiscount() throws InvalidVoucherException {
        Voucher voucher = new Voucher("SALE", 10000, LocalDate.now().plusDays(1));
        order.applyVoucher(voucher);

        voucher.setDiscountAmount(50000);

        assertEquals(10000, order.getDiscount());
        assertEquals(80000, order.getTotalAmount());
    }

    @Test
    void testUpdateStatus_FullFlow_ShouldReachDelivered() {
        order.updateStatus(Order.STATUS_CONFIRMED);
        order.updateStatus(Order.STATUS_PREPARING);
        order.updateStatus(Order.STATUS_READY);
        order.updateStatus(Order.STATUS_DELIVERING);
        order.updateStatus(Order.STATUS_DELIVERED);

        assertEquals(Order.STATUS_DELIVERED, order.getStatus());
    }

    @Test
    void testUpdateStatus_SkipStep_ShouldThrowException() {
        assertThrows(IllegalStateException.class, () -> order.updateStatus(Order.STATUS_DELIVERED));
        assertEquals(Order.STATUS_PENDING, order.getStatus());
    }

    @Test
    void testUpdateStatus_CancelAfterDelivering_ShouldThrowException() {
        order.updateStatus(Order.STATUS_CONFIRMED);
        order.updateStatus(Order.STATUS_PREPARING);
        order.updateStatus(Order.STATUS_READY);
        order.updateStatus(Order.STATUS_DELIVERING);

        assertThrows(IllegalStateException.class, () -> order.updateStatus(Order.STATUS_CANCELLED));
    }

    @Test
    void testUpdateStatus_PendingToPreparing_ShouldBeAllowedForCashOrders() {
        order.updateStatus(Order.STATUS_PREPARING);

        assertEquals(Order.STATUS_PREPARING, order.getStatus());
    }

    @Test
    void testUpdateStatus_PreparingToDelivering_ShouldThrowBecauseNotReady() {
        order.updateStatus(Order.STATUS_PREPARING);

        assertThrows(IllegalStateException.class, () -> order.updateStatus(Order.STATUS_DELIVERING));
        assertEquals(Order.STATUS_PREPARING, order.getStatus());
    }

    @Test
    void testIsActive_DeliveredOrder_ShouldBeFalse() {
        assertTrue(order.isActive());
        order.updateStatus(Order.STATUS_PREPARING);
        order.updateStatus(Order.STATUS_READY);
        order.updateStatus(Order.STATUS_DELIVERING);
        order.updateStatus(Order.STATUS_DELIVERED);

        assertFalse(order.isActive());
    }
}
