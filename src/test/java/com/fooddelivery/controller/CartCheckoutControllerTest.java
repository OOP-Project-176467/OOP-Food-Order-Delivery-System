package com.fooddelivery.controller;

import com.fooddelivery.exception.EmptyCartException;
import com.fooddelivery.exception.InvalidVoucherException;
import com.fooddelivery.exception.ItemNotFoundException;
import com.fooddelivery.model.order.Cart;
import com.fooddelivery.model.order.Order;
import com.fooddelivery.model.payment.ExternalPaymentGateway;
import com.fooddelivery.model.payment.Payment;
import com.fooddelivery.model.payment.Voucher;
import com.fooddelivery.model.restaurant.MenuItem;
import com.fooddelivery.model.restaurant.Restaurant;
import com.fooddelivery.model.user.Customer;
import com.fooddelivery.service.DataStore;
import com.fooddelivery.service.OrderService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

class CartCheckoutControllerTest {
    private DataStore dataStore;
    private OrderService orderService;
    private Customer customer;
    private Restaurant restaurant;
    private Cart cart;

    @BeforeEach
    void setUp() throws Exception {
        dataStore = DataStore.getInstance();
        dataStore.getOrders().clear();
        orderService = new OrderService(dataStore);
        customer = (Customer) dataStore.authenticate("customer", DataStore.DEFAULT_PASSWORD);
        restaurant = dataStore.findRestaurantById("RES_1").orElseThrow();
        restaurant.getMenu().findItem("ITEM_1").setAvailable(true);
        cart = new Cart();
        cart.addItem(restaurant.getMenu().findItem("ITEM_1"), 2);
        cart.addItem(restaurant.getMenu().findItem("ITEM_3"), 1);
    }

    @AfterEach
    void tearDown() throws Exception {
        dataStore.getOrders().clear();
        restaurant.getMenu().findItem("ITEM_1").setAvailable(true);
    }

    @Test
    void testValidateVoucher_ValidCodeCaseInsensitive_ShouldReturnVoucher() throws Exception {
        Voucher voucher = CartCheckoutController.validateVoucher(dataStore, "  welcome10 ");

        assertEquals("WELCOME10", voucher.getCode());
        assertEquals(10000, voucher.getDiscountAmount());
    }

    @Test
    void testValidateVoucher_ExpiredCode_ShouldThrowInvalidVoucher() {
        assertThrows(InvalidVoucherException.class,
                () -> CartCheckoutController.validateVoucher(dataStore, "EXPIRED5"));
    }

    @Test
    void testValidateVoucher_UnknownOrBlankCode_ShouldThrowInvalidVoucher() {
        assertThrows(InvalidVoucherException.class,
                () -> CartCheckoutController.validateVoucher(dataStore, "NO_SUCH_CODE"));
        assertThrows(InvalidVoucherException.class,
                () -> CartCheckoutController.validateVoucher(dataStore, "   "));
    }

    @Test
    void testCalculateDiscountAndTotal_ShouldCapDiscountAtSubtotal() {
        Voucher bigVoucher = new Voucher("BIG", 100000, LocalDate.now().plusDays(1));

        assertEquals(0, CartCheckoutController.calculateDiscount(50000, null));
        assertEquals(50000, CartCheckoutController.calculateDiscount(50000, bigVoucher));
        assertEquals(0, CartCheckoutController.calculateFinalTotal(50000, bigVoucher));
    }

    @Test
    void testResolveCartRestaurant_NullSessionRestaurant_ShouldFindOwnerFromDataStore() {
        Restaurant resolved = CartCheckoutController.resolveCartRestaurant(cart, null, dataStore.getRestaurants());

        assertNotNull(resolved);
        assertEquals("RES_1", resolved.getRestaurantId());
    }

    @Test
    void testCheckoutOrder_ValidCartWithVoucher_ShouldConfirmOrderAndClearCart() throws Exception {
        Order order = CartCheckoutController.checkoutOrder(
                orderService,
                dataStore,
                customer,
                restaurant,
                cart,
                "99 Giai Phong, Ha Noi",
                "WELCOME10",
                new ExternalPaymentGateway(CartCheckoutController.GATEWAY_VNPAY)
        );

        assertEquals(Order.STATUS_CONFIRMED, order.getStatus());
        assertEquals(85000, order.getTotalAmount());
        assertEquals(10000, order.getDiscount());
        assertEquals("99 Giai Phong, Ha Noi", order.getDeliveryAddress());
        assertEquals(Payment.STATUS_COMPLETED, order.getPayment().getStatus());
        assertTrue(cart.isEmpty());
        assertTrue(dataStore.getOrders().contains(order));
    }

    @Test
    void testCheckoutOrder_ValidCartWithoutVoucher_ShouldUseDefaultAddressWhenBlank() throws Exception {
        Order order = CartCheckoutController.checkoutOrder(
                orderService,
                dataStore,
                customer,
                restaurant,
                cart,
                "  ",
                null,
                new ExternalPaymentGateway(CartCheckoutController.GATEWAY_COD)
        );

        assertEquals(Order.STATUS_CONFIRMED, order.getStatus());
        assertEquals(95000, order.getTotalAmount());
        assertEquals(customer.getDeliveryAddress(), order.getDeliveryAddress());
        assertTrue(cart.isEmpty());
    }

    @Test
    void testCheckoutOrder_EmptyCart_ShouldThrowEmptyCart() {
        assertThrows(EmptyCartException.class, () -> CartCheckoutController.checkoutOrder(
                orderService,
                dataStore,
                customer,
                restaurant,
                new Cart(),
                "123 Street",
                null,
                new ExternalPaymentGateway()
        ));
        assertTrue(dataStore.getOrders().isEmpty());
    }

    @Test
    void testCheckoutOrder_ExpiredVoucher_ShouldThrowInvalidVoucherWithoutCreatingOrder() {
        assertThrows(InvalidVoucherException.class, () -> CartCheckoutController.checkoutOrder(
                orderService,
                dataStore,
                customer,
                restaurant,
                cart,
                "123 Street",
                "EXPIRED5",
                new ExternalPaymentGateway()
        ));
        assertFalse(cart.isEmpty());
        assertTrue(dataStore.getOrders().isEmpty());
    }

    @Test
    void testCheckoutOrder_UnavailableItem_ShouldThrowItemNotFoundWithoutClearingCart() throws Exception {
        MenuItem pho = restaurant.getMenu().findItem("ITEM_1");
        pho.setAvailable(false);

        assertThrows(ItemNotFoundException.class, () -> CartCheckoutController.checkoutOrder(
                orderService,
                dataStore,
                customer,
                restaurant,
                cart,
                "123 Street",
                null,
                new ExternalPaymentGateway()
        ));
        assertFalse(cart.isEmpty());
        assertTrue(dataStore.getOrders().isEmpty());
    }

    @Test
    void testGroupCartItemsByRestaurant_MultipleStores_ShouldGroupItemsByOwner() throws Exception {
        Restaurant bunRestaurant = dataStore.findRestaurantById("RES_2").orElseThrow();
        cart.addItem(bunRestaurant.getMenu().findItem("ITEM_4"), 1);

        var grouped = CartCheckoutController.groupCartItemsByRestaurant(cart, dataStore.getRestaurants());

        assertEquals(2, grouped.size());
        assertEquals(2, grouped.get(restaurant).size());
        assertEquals(1, grouped.get(bunRestaurant).size());
    }

    @Test
    void testCheckoutOrders_MultipleStoresWithVoucher_ShouldSplitOrdersAndApplyVoucherToLargestOrder() throws Exception {
        Restaurant bunRestaurant = dataStore.findRestaurantById("RES_2").orElseThrow();
        // RES_1 subtotal = 95,000; RES_2 subtotal = 50,000 -> voucher WELCOME10 (10,000) goes to RES_1
        cart.addItem(bunRestaurant.getMenu().findItem("ITEM_4"), 1);

        Voucher welcome = CartCheckoutController.validateVoucher(dataStore, "WELCOME10");
        assertEquals(10000, CartCheckoutController.calculateMultiStoreDiscount(cart, dataStore.getRestaurants(), welcome));
        assertEquals(135000, CartCheckoutController.calculateMultiStoreFinalTotal(cart, dataStore.getRestaurants(), welcome));

        var orders = CartCheckoutController.checkoutOrders(
                orderService,
                dataStore,
                customer,
                cart,
                "55 Le Thanh Nghi",
                "WELCOME10",
                new ExternalPaymentGateway(CartCheckoutController.GATEWAY_VNPAY)
        );

        assertEquals(2, orders.size());
        Order phoOrder = orders.get(0);
        Order bunOrder = orders.get(1);
        assertEquals("RES_1", phoOrder.getRestaurant().getRestaurantId());
        assertEquals(85000, phoOrder.getTotalAmount());
        assertEquals(10000, phoOrder.getDiscount());
        assertEquals(Order.STATUS_CONFIRMED, phoOrder.getStatus());

        assertEquals("RES_2", bunOrder.getRestaurant().getRestaurantId());
        assertEquals(50000, bunOrder.getTotalAmount());
        assertEquals(0, bunOrder.getDiscount());
        assertEquals(Order.STATUS_CONFIRMED, bunOrder.getStatus());

        assertTrue(cart.isEmpty());
        assertEquals(2, dataStore.getOrders().size());
    }

    @Test
    void testCheckoutOrders_UnavailableItemInSecondStore_ShouldThrowWithoutCreatingAnyOrder() throws Exception {
        Restaurant bunRestaurant = dataStore.findRestaurantById("RES_2").orElseThrow();
        MenuItem bunCha = bunRestaurant.getMenu().findItem("ITEM_4");
        cart.addItem(bunCha, 1);
        bunCha.setAvailable(false);
        try {
            assertThrows(ItemNotFoundException.class, () -> CartCheckoutController.checkoutOrders(
                    orderService,
                    dataStore,
                    customer,
                    cart,
                    "55 Le Thanh Nghi",
                    null,
                    new ExternalPaymentGateway()
            ));
            assertFalse(cart.isEmpty());
            assertTrue(dataStore.getOrders().isEmpty());
        } finally {
            bunCha.setAvailable(true);
        }
    }

    @Test
    void testCheckoutOrders_ExpiredVoucherWithMultipleStores_ShouldThrowWithoutCreatingAnyOrder() throws Exception {
        Restaurant bunRestaurant = dataStore.findRestaurantById("RES_2").orElseThrow();
        cart.addItem(bunRestaurant.getMenu().findItem("ITEM_4"), 1);

        assertThrows(InvalidVoucherException.class, () -> CartCheckoutController.checkoutOrders(
                orderService,
                dataStore,
                customer,
                cart,
                "55 Le Thanh Nghi",
                "EXPIRED5",
                new ExternalPaymentGateway()
        ));
        assertFalse(cart.isEmpty());
        assertTrue(dataStore.getOrders().isEmpty());
    }
}
