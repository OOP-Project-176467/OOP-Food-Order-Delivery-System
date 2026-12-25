package com.fooddelivery.database;

import com.fooddelivery.model.order.Cart;
import com.fooddelivery.model.order.Order;
import com.fooddelivery.model.order.OrderStatus;
import com.fooddelivery.model.payment.ExternalPaymentGateway;
import com.fooddelivery.model.payment.PaymentStatus;
import com.fooddelivery.model.payment.Review;
import com.fooddelivery.model.payment.Voucher;
import com.fooddelivery.model.restaurant.MenuItem;
import com.fooddelivery.model.restaurant.Restaurant;
import com.fooddelivery.model.user.Admin;
import com.fooddelivery.model.user.Customer;
import com.fooddelivery.model.user.Driver;
import com.fooddelivery.model.user.RestaurantStaff;
import com.fooddelivery.service.DataStore;
import com.fooddelivery.service.OrderService;
import com.fooddelivery.util.PasswordUtil;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

class SqlitePersistenceTest {

    @TempDir
    Path tempDir;

    @Test
    void testInitialize_FirstRun_ShouldCreateDatabaseFileAndSeedMockData() {
        Path dbFile = tempDir.resolve("nested/fooddelivery.db");

        DataStore store = new DataStore(DatabaseManager.forFile(dbFile));

        assertTrue(Files.exists(dbFile));
        assertEquals(4, store.getUsers().size());
        assertEquals(2, store.getRestaurants().size());
        assertEquals(3, store.getVouchers().size());
        assertTrue(store.getOrders().isEmpty());
    }

    @Test
    void testRegisterUser_AcrossRestarts_ShouldPersistAllUserRoles() throws Exception {
        Path dbFile = tempDir.resolve("users.db");
        DataStore firstSession = new DataStore(DatabaseManager.forFile(dbFile));

        Customer newCustomer = new Customer("alice", PasswordUtil.hash("alice123"),
                "alice@mail.com", "0909111222", "100 Nguyen Trai");
        Driver newDriver = new Driver("bob_drv", PasswordUtil.hash("bob123"),
                "bob@mail.com", "0909333444", "29B-54321");
        newDriver.setAvailable(true);
        RestaurantStaff newStaff = new RestaurantStaff("chef_01", PasswordUtil.hash("chef123"),
                "chef@mail.com", "0909555666", "Head Chef");
        Admin newAdmin = new Admin("superadmin", PasswordUtil.hash("admin123"),
                "super@mail.com", "0909777888", 5);

        firstSession.registerUser(newCustomer);
        firstSession.registerUser(newDriver);
        firstSession.updateUser(newDriver);
        firstSession.registerUser(newStaff);
        firstSession.registerUser(newAdmin);

        DataStore restartedSession = new DataStore(DatabaseManager.forFile(dbFile));

        Customer loadedCustomer = assertInstanceOf(Customer.class, restartedSession.authenticate("alice", "alice123"));
        assertEquals(newCustomer.getUserId(), loadedCustomer.getUserId());
        assertEquals("100 Nguyen Trai", loadedCustomer.getDeliveryAddress());

        Driver loadedDriver = assertInstanceOf(Driver.class, restartedSession.authenticate("bob_drv", "bob123"));
        assertEquals("29B-54321", loadedDriver.getVehicleNumber());
        assertTrue(loadedDriver.isAvailable());

        RestaurantStaff loadedStaff = assertInstanceOf(RestaurantStaff.class, restartedSession.authenticate("chef_01", "chef123"));
        assertEquals(newStaff.getStaffId(), loadedStaff.getStaffId());
        assertEquals("Restaurant Head Chef", loadedStaff.getRole());

        Admin loadedAdmin = assertInstanceOf(Admin.class, restartedSession.authenticate("superadmin", "admin123"));
        assertEquals(5, loadedAdmin.getAdminLevel());
    }

    @Test
    void testOrderFullLifecycle_AcrossRestarts_ShouldPersistOrderItemsVoucherPaymentAndReview() throws Exception {
        Path dbFile = tempDir.resolve("orders.db");
        DataStore firstSession = new DataStore(DatabaseManager.forFile(dbFile));
        OrderService firstService = new OrderService(firstSession);

        Customer customer = (Customer) firstSession.authenticate("customer", DataStore.DEFAULT_PASSWORD);
        Restaurant restaurant = firstSession.findRestaurantById("RES_1").orElseThrow();
        Cart cart = new Cart();
        cart.addItem(restaurant.getMenu().findItem("ITEM_1"), 2);
        cart.addItem(restaurant.getMenu().findItem("ITEM_3"), 1);

        Order created = firstService.placeOrder(customer, restaurant, cart, "77 Tran Dai Nghia");
        firstService.applyVoucher(created, "WELCOME10");
        firstService.payOrder(created, new ExternalPaymentGateway("VNPay"));
        firstService.updateOrderStatus(created, OrderStatus.PREPARING);
        firstService.updateOrderStatus(created, OrderStatus.READY);
        firstService.updateOrderStatus(created, OrderStatus.DELIVERING);
        firstService.updateOrderStatus(created, OrderStatus.DELIVERED);
        Review review = firstService.submitReview(created, 5, "Fast delivery and hot broth");

        DataStore restartedSession = new DataStore(DatabaseManager.forFile(dbFile));
        Order reloaded = restartedSession.findOrderById(created.getOrderId()).orElseThrow();

        assertEquals(created.getOrderId(), reloaded.getOrderId());
        assertEquals(created.getOrderDate(), reloaded.getOrderDate());
        assertEquals(customer.getUserId(), reloaded.getCustomer().getUserId());
        assertEquals("RES_1", reloaded.getRestaurant().getRestaurantId());
        assertEquals("77 Tran Dai Nghia", reloaded.getDeliveryAddress());
        assertEquals(OrderStatus.DELIVERED, reloaded.getStatus());
        assertEquals(2, reloaded.getItems().size());
        assertNotNull(reloaded.getVoucher());
        assertEquals("WELCOME10", reloaded.getVoucher().getCode());
        assertEquals(10000, reloaded.getDiscount());
        assertEquals(85000, reloaded.getTotalAmount());
        assertNotNull(reloaded.getPayment());
        assertEquals(PaymentStatus.COMPLETED, reloaded.getPayment().getStatus());
        assertEquals(85000, reloaded.getPayment().getAmount());
        assertNotNull(reloaded.getReview());
        assertEquals(review.getReviewId(), reloaded.getReview().getReviewId());
        assertEquals(5, reloaded.getReview().getRating());
        assertEquals("Fast delivery and hot broth", reloaded.getReview().getComment());
        assertEquals(1, restartedSession.findOrdersByCustomer((Customer) restartedSession.authenticate("customer", DataStore.DEFAULT_PASSWORD)).size());

        // Creating another order after restart must generate a non-colliding ID.
        OrderService restartedService = new OrderService(restartedSession);
        Customer reloadedCustomer = (Customer) restartedSession.authenticate("customer", DataStore.DEFAULT_PASSWORD);
        Restaurant reloadedRestaurant = restartedSession.findRestaurantById("RES_2").orElseThrow();
        Cart secondCart = new Cart();
        secondCart.addItem(reloadedRestaurant.getMenu().findItem("ITEM_4"), 1);
        Order secondOrder = restartedService.placeOrder(reloadedCustomer, reloadedRestaurant, secondCart, null);

        assertNotEquals(created.getOrderId(), secondOrder.getOrderId());
        assertEquals(2, restartedSession.getOrders().size());
    }

    @Test
    void testSaveRestaurantMenuItemAndVoucher_AcrossRestarts_ShouldPersistChanges() throws Exception {
        Path dbFile = tempDir.resolve("catalog.db");
        DataStore firstSession = new DataStore(DatabaseManager.forFile(dbFile));

        Restaurant banhMi = new Restaurant("RES_3", "Banh Mi Pho", "50 Hang Bac, Ha Noi");
        banhMi.setRating(4.9f);
        banhMi.getMenu().addItem(new MenuItem("ITEM_7", "Banh mi thit", "Classic pork banh mi", 25000));
        firstSession.saveRestaurant(banhMi);

        firstSession.saveMenuItem("RES_1", new MenuItem("ITEM_1", "Pho bo dac biet", "Special beef noodle soup", 55000, false));
        firstSession.deleteMenuItem("RES_1", "ITEM_3");

        firstSession.saveVoucher(new Voucher("VIP20", 20000, LocalDate.now().plusDays(14)));
        firstSession.deleteVoucher("EXPIRED5");

        DataStore restartedSession = new DataStore(DatabaseManager.forFile(dbFile));

        Restaurant reloadedBanhMi = restartedSession.findRestaurantById("RES_3").orElseThrow();
        assertEquals("Banh Mi Pho", reloadedBanhMi.getName());
        assertEquals(4.9f, reloadedBanhMi.getRating(), 0.01f);
        assertEquals("Banh mi thit", reloadedBanhMi.getMenu().findItem("ITEM_7").getName());

        Restaurant reloadedPho = restartedSession.findRestaurantById("RES_1").orElseThrow();
        MenuItem updatedItem = reloadedPho.getMenu().findItem("ITEM_1");
        assertEquals("Pho bo dac biet", updatedItem.getName());
        assertEquals(55000, updatedItem.getPrice());
        assertFalse(updatedItem.isAvailable());
        assertEquals(2, reloadedPho.getMenu().getItems().size());

        assertTrue(restartedSession.findVoucherByCode("VIP20").isPresent());
        assertTrue(restartedSession.findVoucherByCode("EXPIRED5").isEmpty());
    }

    @Test
    void testSecondStartup_ExistingDatabase_ShouldNotDuplicateSeedData() {
        Path dbFile = tempDir.resolve("noseeddup.db");

        DataStore first = new DataStore(DatabaseManager.forFile(dbFile));
        int initialUsers = first.getUsers().size();
        int initialRestaurants = first.getRestaurants().size();
        int initialVouchers = first.getVouchers().size();

        DataStore second = new DataStore(DatabaseManager.forFile(dbFile));

        assertEquals(initialUsers, second.getUsers().size());
        assertEquals(initialRestaurants, second.getRestaurants().size());
        assertEquals(initialVouchers, second.getVouchers().size());
    }

    @Test
    void testResolveDbUrl_SystemPropertyAndPropertiesFile_ShouldFollowPriority() throws Exception {
        Path propsFile = tempDir.resolve("database.properties");
        Files.writeString(propsFile, "db.url=jdbc:sqlite:custom/from_file.db\n");

        System.clearProperty(DatabaseManager.DB_URL_PROPERTY);
        assertEquals("jdbc:sqlite:custom/from_file.db", DatabaseManager.resolveJdbcUrl(propsFile));

        try {
            System.setProperty(DatabaseManager.DB_URL_PROPERTY, "jdbc:sqlite:custom/from_sysprop.db");
            assertEquals("jdbc:sqlite:custom/from_sysprop.db", DatabaseManager.resolveJdbcUrl(propsFile));
        } finally {
            System.clearProperty(DatabaseManager.DB_URL_PROPERTY);
        }

        assertEquals(DatabaseManager.DEFAULT_DB_URL, DatabaseManager.resolveJdbcUrl(tempDir.resolve("missing.properties")));
    }

    @Test
    void testUpdateAndDeleteVoucher_ReferencedByOrder_ShouldPreserveHistoricalOrderDiscountAcrossRestarts() throws Exception {
        Path dbFile = tempDir.resolve("voucher_snapshot.db");
        DataStore store = new DataStore(DatabaseManager.forFile(dbFile));
        OrderService service = new OrderService(store);

        Customer customer = (Customer) store.authenticate("customer", DataStore.DEFAULT_PASSWORD);
        Restaurant restaurant = store.findRestaurantById("RES_1").orElseThrow();
        Cart cart = new Cart();
        cart.addItem(restaurant.getMenu().findItem("ITEM_1"), 2); // 90,000
        Order order = service.placeOrder(customer, restaurant, cart, null);
        service.applyVoucher(order, "WELCOME10"); // -10,000 => 80,000
        service.payOrder(order, new ExternalPaymentGateway("VNPay"));

        // Update voucher discount and restart -> historical order must retain original 10,000 discount.
        store.saveVoucher(new Voucher("WELCOME10", 30000, LocalDate.now().plusMonths(6)));
        DataStore afterUpdate = new DataStore(DatabaseManager.forFile(dbFile));
        Order reloadedAfterUpdate = afterUpdate.findOrderById(order.getOrderId()).orElseThrow();
        assertEquals(30000, afterUpdate.findVoucherByCode("WELCOME10").orElseThrow().getDiscountAmount());
        assertEquals(10000, reloadedAfterUpdate.getDiscount());
        assertEquals(80000, reloadedAfterUpdate.getTotalAmount());
        assertEquals(80000, reloadedAfterUpdate.getPayment().getAmount());

        // Delete referenced voucher (no FK failure) and restart -> historical discount and total remain intact.
        assertDoesNotThrow(() -> afterUpdate.deleteVoucher("WELCOME10"));
        DataStore afterDelete = new DataStore(DatabaseManager.forFile(dbFile));
        assertTrue(afterDelete.findVoucherByCode("WELCOME10").isEmpty());
        Order reloadedAfterDelete = afterDelete.findOrderById(order.getOrderId()).orElseThrow();
        assertNull(reloadedAfterDelete.getVoucher());
        assertEquals(10000, reloadedAfterDelete.getDiscount());
        assertEquals(80000, reloadedAfterDelete.getTotalAmount());
    }

    @Test
    void testEntityEquality_AfterReloadFromDatabase_ShouldStillMatchOrdersByRestaurantAndDriver() throws Exception {
        Path dbFile = tempDir.resolve("reload_eq.db");
        DataStore store = new DataStore(DatabaseManager.forFile(dbFile));
        OrderService service = new OrderService(store);

        Customer customer = (Customer) store.authenticate("customer", DataStore.DEFAULT_PASSWORD);
        Driver driver = (Driver) store.authenticate("driver", DataStore.DEFAULT_PASSWORD);
        Restaurant restaurant = store.findRestaurantById("RES_1").orElseThrow();
        Cart cart = new Cart();
        cart.addItem(restaurant.getMenu().findItem("ITEM_1"), 1);
        Order order = service.placeOrder(customer, restaurant, cart, null);
        service.acceptOrder(order);
        service.markOrderReady(order);
        service.setDriverAvailability(driver, true);
        service.deliverOrder(driver, order);

        // Reload creates fresh entity instances; lookups using previously held references must still work.
        store.reloadFromDatabase();

        assertEquals(1, store.findOrdersByRestaurant(restaurant).size());
        assertEquals(1, store.findOrdersByDriver(driver).size());
        assertTrue(store.hasActiveOrders(driver));
        assertTrue(store.hasActiveOrders(restaurant));
    }
}
