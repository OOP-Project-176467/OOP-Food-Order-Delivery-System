package com.fooddelivery.service;

import com.fooddelivery.exception.EmptyCartException;
import com.fooddelivery.exception.InvalidInputException;
import com.fooddelivery.exception.InvalidVoucherException;
import com.fooddelivery.exception.ItemNotFoundException;
import com.fooddelivery.model.order.Cart;
import com.fooddelivery.model.order.Order;
import com.fooddelivery.model.order.OrderStatus;
import com.fooddelivery.model.payment.ExternalPaymentGateway;
import com.fooddelivery.model.payment.PaymentStatus;
import com.fooddelivery.model.payment.Review;
import com.fooddelivery.model.payment.Voucher;
import com.fooddelivery.model.restaurant.MenuItem;
import com.fooddelivery.model.restaurant.Restaurant;
import com.fooddelivery.model.user.Customer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

class OrderServiceTest {
    private DataStore dataStore;
    private OrderService orderService;
    private Customer customer;
    private Restaurant restaurant;
    private Cart cart;

    @BeforeEach
    void setUp() throws Exception {
        dataStore = new DataStore();
        orderService = new OrderService(dataStore);
        customer = (Customer) dataStore.authenticate("customer", DataStore.DEFAULT_PASSWORD);
        restaurant = dataStore.findRestaurantById("RES_1").orElseThrow();
        cart = new Cart();
        cart.addItem(restaurant.getMenu().findItem("ITEM_1"), 2);
        cart.addItem(restaurant.getMenu().findItem("ITEM_3"), 1);
    }

    private Order deliveredOrder() throws Exception {
        Order order = orderService.placeOrder(customer, restaurant, cart, null);
        orderService.payOrder(order, new ExternalPaymentGateway());
        orderService.updateOrderStatus(order, OrderStatus.PREPARING);
        orderService.updateOrderStatus(order, OrderStatus.COOKED);
        orderService.updateOrderStatus(order, OrderStatus.WAITING_FOR_DRIVER);
        orderService.updateOrderStatus(order, OrderStatus.DELIVERING);
        orderService.updateOrderStatus(order, OrderStatus.DELIVERED);
        return order;
    }

    @Test
    void testPlaceOrder_ValidCart_ShouldCreatePendingOrderAndClearCart() throws Exception {
        Order order = orderService.placeOrder(customer, restaurant, cart, "Office");

        assertEquals(OrderStatus.PENDING, order.getStatus());
        assertEquals(95000, order.getTotalAmount());
        assertEquals(2, order.getItems().size());
        assertEquals("Office", order.getDeliveryAddress());
        assertTrue(cart.isEmpty());
        assertTrue(dataStore.getOrders().contains(order));
        assertEquals(1, dataStore.findOrdersByCustomer(customer).size());
    }

    @Test
    void testPlaceOrder_BlankAddress_ShouldUseCustomerDefaultAddress() throws Exception {
        Order order = orderService.placeOrder(customer, restaurant, cart, "  ");

        assertEquals(customer.getDeliveryAddress(), order.getDeliveryAddress());
    }

    @Test
    void testPlaceOrder_EmptyCart_ShouldThrowEmptyCart() {
        assertThrows(EmptyCartException.class,
                () -> orderService.placeOrder(customer, restaurant, new Cart(), null));
        assertTrue(dataStore.getOrders().isEmpty());
    }

    @Test
    void testPlaceOrder_ItemFromOtherRestaurant_ShouldThrowItemNotFound() throws Exception {
        Restaurant other = dataStore.findRestaurantById("RES_2").orElseThrow();
        Cart otherCart = new Cart();
        otherCart.addItem(other.getMenu().findItem("ITEM_4"), 1);

        assertThrows(ItemNotFoundException.class,
                () -> orderService.placeOrder(customer, restaurant, otherCart, null));
        assertFalse(otherCart.isEmpty());
    }

    @Test
    void testPlaceOrder_UnavailableItem_ShouldThrowItemNotFound() throws Exception {
        MenuItem pho = restaurant.getMenu().findItem("ITEM_1");
        pho.setAvailable(false);

        assertThrows(ItemNotFoundException.class,
                () -> orderService.placeOrder(customer, restaurant, cart, null));
    }

    @Test
    void testApplyVoucher_ValidCode_ShouldReduceTotal() throws Exception {
        Order order = orderService.placeOrder(customer, restaurant, cart, null);

        double total = orderService.applyVoucher(order, "welcome10");

        assertEquals(85000, total);
    }

    @Test
    void testApplyVoucher_UnknownCode_ShouldThrowInvalidVoucher() throws Exception {
        Order order = orderService.placeOrder(customer, restaurant, cart, null);

        assertThrows(InvalidVoucherException.class, () -> orderService.applyVoucher(order, "NOPE"));
    }

    @Test
    void testApplyVoucher_ExpiredCode_ShouldThrowInvalidVoucher() throws Exception {
        Order order = orderService.placeOrder(customer, restaurant, cart, null);

        assertThrows(InvalidVoucherException.class, () -> orderService.applyVoucher(order, "EXPIRED5"));
        assertEquals(95000, order.getTotalAmount());
    }

    @Test
    void testPayOrder_SuccessfulGateway_ShouldConfirmOrder() throws Exception {
        Order order = orderService.placeOrder(customer, restaurant, cart, null);
        orderService.applyVoucher(order, "WELCOME10");

        boolean paid = orderService.payOrder(order, new ExternalPaymentGateway());

        assertTrue(paid);
        assertEquals(OrderStatus.CONFIRMED, order.getStatus());
        assertEquals(PaymentStatus.COMPLETED, order.getPayment().getStatus());
        assertEquals(85000, order.getPayment().getAmount());
    }

    @Test
    void testPayOrder_FailedGateway_ShouldKeepOrderPending() throws Exception {
        Order order = orderService.placeOrder(customer, restaurant, cart, null);

        boolean paid = orderService.payOrder(order, amount -> false);

        assertFalse(paid);
        assertEquals(OrderStatus.PENDING, order.getStatus());
        assertEquals(PaymentStatus.FAILED, order.getPayment().getStatus());
    }

    @Test
    void testPayOrder_AlreadyConfirmed_ShouldThrowException() throws Exception {
        Order order = orderService.placeOrder(customer, restaurant, cart, null);
        orderService.payOrder(order, new ExternalPaymentGateway());

        assertThrows(IllegalStateException.class,
                () -> orderService.payOrder(order, new ExternalPaymentGateway()));
    }

    @Test
    void testUpdateOrderStatus_InvalidTransition_ShouldThrowException() throws Exception {
        Order order = orderService.placeOrder(customer, restaurant, cart, null);

        assertThrows(IllegalStateException.class,
                () -> orderService.updateOrderStatus(order, OrderStatus.DELIVERED));
    }

    @Test
    void testSubmitReview_DeliveredOrder_ShouldAttachReview() throws Exception {
        Order order = deliveredOrder();

        Review review = orderService.submitReview(order, 5, "Very tasty");

        assertSame(review, order.getReview());
        assertEquals(5, review.getRating());
    }

    @Test
    void testSubmitReview_NotDelivered_ShouldThrowException() throws Exception {
        Order order = orderService.placeOrder(customer, restaurant, cart, null);

        assertThrows(IllegalStateException.class, () -> orderService.submitReview(order, 5, "Good"));
    }

    @Test
    void testSubmitReview_SecondReview_ShouldThrowException() throws Exception {
        Order order = deliveredOrder();
        orderService.submitReview(order, 4, "Good");

        assertThrows(IllegalStateException.class, () -> orderService.submitReview(order, 5, "Again"));
    }

    @Test
    void testSubmitReview_MultipleReviews_ShouldUpdateRestaurantAverageRatingAndOrderNewestFirst() throws Exception {
        Order firstOrder = deliveredOrder();
        orderService.submitReview(firstOrder, 5, "Excellent pho");

        Cart secondCart = new Cart();
        secondCart.addItem(restaurant.getMenu().findItem("ITEM_2"), 1);
        Order secondOrder = orderService.placeOrder(customer, restaurant, secondCart, null);
        orderService.payOrder(secondOrder, new ExternalPaymentGateway());
        orderService.updateOrderStatus(secondOrder, OrderStatus.PREPARING);
        orderService.updateOrderStatus(secondOrder, OrderStatus.COOKED);
        orderService.updateOrderStatus(secondOrder, OrderStatus.WAITING_FOR_DRIVER);
        orderService.updateOrderStatus(secondOrder, OrderStatus.DELIVERING);
        orderService.updateOrderStatus(secondOrder, OrderStatus.DELIVERED);
        orderService.submitReview(secondOrder, 4, "Very good");

        // Unreviewed order at the same restaurant should not be included.
        Cart thirdCart = new Cart();
        thirdCart.addItem(restaurant.getMenu().findItem("ITEM_3"), 1);
        orderService.placeOrder(customer, restaurant, thirdCart, null);

        assertEquals(4.5f, restaurant.getRating(), 0.01f);
        assertEquals(2, dataStore.findReviewedOrdersByRestaurant("RES_1").size());
        assertTrue(dataStore.findReviewedOrdersByRestaurant("RES_2").isEmpty());
    }

    @Test
    void testValidateVoucher_ValidExpiredAndUnknown_ShouldHandleAllCases() throws Exception {
        Voucher voucher = orderService.validateVoucher("  welcome10 ");

        assertEquals("WELCOME10", voucher.getCode());
        assertEquals(10000, voucher.getDiscountAmount());
        assertThrows(InvalidVoucherException.class, () -> orderService.validateVoucher("EXPIRED5"));
        assertThrows(InvalidVoucherException.class, () -> orderService.validateVoucher("NO_SUCH_CODE"));
        assertThrows(InvalidVoucherException.class, () -> orderService.validateVoucher("   "));
    }

    @Test
    void testCalculateDiscountAndTotal_ShouldCapDiscountAtSubtotal() {
        Voucher bigVoucher = new Voucher("BIG", 100000, LocalDate.now().plusDays(1));

        assertEquals(0, OrderService.calculateDiscount(50000, null));
        assertEquals(50000, OrderService.calculateDiscount(50000, bigVoucher));
        assertEquals(0, OrderService.calculateFinalTotal(50000, bigVoucher));
    }

    @Test
    void testResolveDeliveryAddress_BlankAddress_ShouldFallbackOrThrow() throws Exception {
        assertEquals(customer.getDeliveryAddress(), orderService.resolveDeliveryAddress(customer, "   "));
        assertEquals("99 Giai Phong", orderService.resolveDeliveryAddress(customer, " 99 Giai Phong "));

        Customer noAddressCustomer = new Customer("no_addr", "h", "a@b.com", "0901234567", "  ");
        assertThrows(InvalidInputException.class, () -> orderService.resolveDeliveryAddress(noAddressCustomer, " "));
    }

    @Test
    void testCheckoutOrder_ValidCartWithVoucher_ShouldConfirmOrderAndClearCart() throws Exception {
        Order order = orderService.checkoutOrder(
                customer,
                restaurant,
                cart,
                "99 Giai Phong, Ha Noi",
                "WELCOME10",
                new ExternalPaymentGateway("VNPay")
        );

        assertEquals(OrderStatus.CONFIRMED, order.getStatus());
        assertEquals(85000, order.getTotalAmount());
        assertEquals(10000, order.getDiscount());
        assertEquals("99 Giai Phong, Ha Noi", order.getDeliveryAddress());
        assertEquals(PaymentStatus.COMPLETED, order.getPayment().getStatus());
        assertTrue(cart.isEmpty());
        assertTrue(dataStore.getOrders().contains(order));
    }

    @Test
    void testCheckoutOrders_CashOnDelivery_ShouldLeavePendingWithNullPaymentAndClearCart() throws Exception {
        var orders = orderService.checkoutOrders(
                customer,
                cart,
                "99 Giai Phong, Ha Noi",
                "WELCOME10",
                null
        );

        assertEquals(1, orders.size());
        Order codOrder = orders.get(0);
        assertEquals(OrderStatus.PENDING, codOrder.getStatus());
        assertNull(codOrder.getPayment());
        assertEquals(85000, codOrder.getTotalAmount());
        assertTrue(cart.isEmpty());
    }

    @Test
    void testCheckoutOrders_FailedOnlinePayment_ShouldNotClearCart() throws Exception {
        var orders = orderService.checkoutOrders(
                customer,
                cart,
                "99 Giai Phong, Ha Noi",
                null,
                amount -> false
        );

        assertEquals(1, orders.size());
        assertEquals(OrderStatus.PENDING, orders.get(0).getStatus());
        assertEquals(PaymentStatus.FAILED, orders.get(0).getPayment().getStatus());
        assertFalse(cart.isEmpty());
    }

    @Test
    void testCheckoutOrder_EmptyCartExpiredVoucherOrUnavailableItem_ShouldThrowWithoutCreatingOrder() throws Exception {
        assertThrows(EmptyCartException.class, () -> orderService.checkoutOrder(
                customer, restaurant, new Cart(), "123 Street", null, new ExternalPaymentGateway()
        ));
        assertThrows(InvalidVoucherException.class, () -> orderService.checkoutOrder(
                customer, restaurant, cart, "123 Street", "EXPIRED5", new ExternalPaymentGateway()
        ));

        restaurant.getMenu().findItem("ITEM_1").setAvailable(false);
        assertThrows(ItemNotFoundException.class, () -> orderService.checkoutOrder(
                customer, restaurant, cart, "123 Street", null, new ExternalPaymentGateway()
        ));
        assertFalse(cart.isEmpty());
        assertTrue(dataStore.getOrders().isEmpty());
    }

    @Test
    void testCheckoutOrders_MultipleStoresWithVoucher_ShouldSplitOrdersAndApplyVoucherToLargestOrder() throws Exception {
        Restaurant bunRestaurant = dataStore.findRestaurantById("RES_2").orElseThrow();
        cart.addItem(bunRestaurant.getMenu().findItem("ITEM_4"), 1);

        Voucher welcome = orderService.validateVoucher("WELCOME10");
        assertEquals(10000, orderService.calculateMultiStoreDiscount(cart, welcome));
        assertEquals(135000, orderService.calculateMultiStoreFinalTotal(cart, welcome));

        var orders = orderService.checkoutOrders(
                customer,
                cart,
                "55 Le Thanh Nghi",
                "WELCOME10",
                new ExternalPaymentGateway("VNPay")
        );

        assertEquals(2, orders.size());
        Order phoOrder = orders.get(0);
        Order bunOrder = orders.get(1);
        assertEquals("RES_1", phoOrder.getRestaurant().getRestaurantId());
        assertEquals(85000, phoOrder.getTotalAmount());
        assertEquals(10000, phoOrder.getDiscount());
        assertEquals(OrderStatus.CONFIRMED, phoOrder.getStatus());

        assertEquals("RES_2", bunOrder.getRestaurant().getRestaurantId());
        assertEquals(50000, bunOrder.getTotalAmount());
        assertEquals(0, bunOrder.getDiscount());
        assertEquals(OrderStatus.CONFIRMED, bunOrder.getStatus());

        assertTrue(cart.isEmpty());
        assertEquals(2, dataStore.getOrders().size());
    }

    @Test
    void testCheckoutOrders_UnavailableItemOrExpiredVoucherInSecondStore_ShouldNotCreateAnyOrder() throws Exception {
        Restaurant bunRestaurant = dataStore.findRestaurantById("RES_2").orElseThrow();
        MenuItem bunCha = bunRestaurant.getMenu().findItem("ITEM_4");
        cart.addItem(bunCha, 1);

        assertThrows(InvalidVoucherException.class, () -> orderService.checkoutOrders(
                customer, cart, "55 Le Thanh Nghi", "EXPIRED5", new ExternalPaymentGateway()
        ));

        bunCha.setAvailable(false);
        assertThrows(ItemNotFoundException.class, () -> orderService.checkoutOrders(
                customer, cart, "55 Le Thanh Nghi", null, new ExternalPaymentGateway()
        ));

        assertFalse(cart.isEmpty());
        assertTrue(dataStore.getOrders().isEmpty());
    }

    @Test
    void testValidateReviewInput_BoundaryCases_ShouldValidateCorrectly() {
        assertNotNull(OrderService.validateReviewInput(0, "Nice"));
        assertNotNull(OrderService.validateReviewInput(6, ""));
        assertNotNull(OrderService.validateReviewInput(5, "a".repeat(OrderService.MAX_REVIEW_COMMENT_LENGTH + 1)));
        assertNull(OrderService.validateReviewInput(5, null));
        assertNull(OrderService.validateReviewInput(1, "   "));
    }

    @Test
    void testMatchesFilter_OrderStates_ShouldFilterAccurately() throws Exception {
        Order order = orderService.placeOrder(customer, restaurant, cart, null);

        assertTrue(OrderService.matchesFilter(order, OrderService.FILTER_NEW));
        assertTrue(OrderService.matchesFilter(order, OrderService.FILTER_ACTIVE));
        assertFalse(OrderService.matchesFilter(order, OrderService.FILTER_DONE));

        order.updateStatus(OrderStatus.PREPARING);
        assertFalse(OrderService.matchesFilter(order, OrderService.FILTER_NEW));
        assertTrue(OrderService.matchesFilter(order, OrderService.FILTER_PREPARING));

        Order cancelled = orderService.placeOrder(customer, restaurant, singleItemCart(), null);
        cancelled.updateStatus(OrderStatus.CANCELLED);
        assertFalse(OrderService.matchesFilter(cancelled, OrderService.FILTER_ACTIVE));
        assertTrue(OrderService.matchesFilter(cancelled, OrderService.FILTER_DONE));
        assertTrue(OrderService.matchesFilter(cancelled, OrderService.FILTER_ALL));
    }

    private Cart singleItemCart() throws Exception {
        Cart c = new Cart();
        c.addItem(restaurant.getMenu().findItem("ITEM_3"), 1);
        return c;
    }

    @Test
    void testVoucherSingleUsePerCustomer_AlreadyUsedOrder_ShouldRejectReuseUnlessCancelled() throws Exception {
        Order first = orderService.placeOrder(customer, restaurant, cart, null);
        orderService.applyVoucher(first, "WELCOME10");

        // Same customer cannot reuse WELCOME10 on another order while first order is active/delivered.
        assertThrows(InvalidVoucherException.class,
                () -> orderService.validateVoucherForCustomer(customer, "WELCOME10"));
        Order second = orderService.placeOrder(customer, restaurant, singleItemCart(), null);
        assertThrows(InvalidVoucherException.class,
                () -> orderService.applyVoucher(second, "WELCOME10"));

        // A different customer can still use WELCOME10.
        Customer otherCustomer = new Customer("customer2", "hash", "c2@mail.com", "0901999999", "Addr 2");
        dataStore.registerUser(otherCustomer);
        assertEquals("WELCOME10", orderService.validateVoucherForCustomer(otherCustomer, "WELCOME10").getCode());

        // If the first order is cancelled, the original customer can reuse WELCOME10.
        orderService.rejectOrder(first);
        assertEquals("WELCOME10", orderService.validateVoucherForCustomer(customer, "WELCOME10").getCode());
    }
}
