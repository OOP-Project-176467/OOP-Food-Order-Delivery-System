package com.fooddelivery.database;

import com.fooddelivery.exception.AuthenticationException;
import com.fooddelivery.model.order.Cart;
import com.fooddelivery.model.order.Order;
import com.fooddelivery.model.payment.ExternalPaymentGateway;
import com.fooddelivery.model.restaurant.MenuItem;
import com.fooddelivery.model.restaurant.Restaurant;
import com.fooddelivery.model.user.Admin;
import com.fooddelivery.model.user.Customer;
import com.fooddelivery.model.user.Driver;
import com.fooddelivery.model.user.RestaurantStaff;
import com.fooddelivery.service.AdminService;
import com.fooddelivery.service.DataStore;
import com.fooddelivery.service.MenuService;
import com.fooddelivery.service.OrderService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.sql.ResultSet;
import java.sql.Statement;

import static org.junit.jupiter.api.Assertions.*;

class SqliteWorkflowPersistenceTest {

    @TempDir
    Path tempDir;

    private Path dbFile;
    private DataStore store;
    private OrderService orderService;

    @BeforeEach
    void setUp() {
        dbFile = tempDir.resolve("workflow.db");
        store = openStore();
        orderService = new OrderService(store);
    }

    private DataStore openStore() {
        return new DataStore(DatabaseManager.forFile(dbFile));
    }

    private Order placeReadyOrder() throws Exception {
        Customer customer = (Customer) store.authenticate("customer", DataStore.DEFAULT_PASSWORD);
        Restaurant restaurant = store.findRestaurantById("RES_1").orElseThrow();
        Cart cart = new Cart();
        cart.addItem(restaurant.getMenu().findItem("ITEM_1"), 1);
        Order order = orderService.placeOrder(customer, restaurant, cart, null);
        orderService.payOrder(order, new ExternalPaymentGateway());
        orderService.acceptOrder(order);
        orderService.markOrderReady(order);
        return order;
    }

    private Order placeDeliveredOrder() throws Exception {
        Order order = placeReadyOrder();
        Driver driver = (Driver) store.authenticate("driver", DataStore.DEFAULT_PASSWORD);
        orderService.setDriverAvailability(driver, true);
        orderService.deliverOrder(driver, order);
        orderService.completeDelivery(driver, order);
        return order;
    }

    @Test
    void testSeededStaff_AfterRestart_ShouldKeepAssignedRestaurant() throws Exception {
        RestaurantStaff staff = (RestaurantStaff) openStore().authenticate("staff", DataStore.DEFAULT_PASSWORD);

        assertEquals("RES_1", staff.getRestaurantId());
    }

    @Test
    void testAssignRestaurant_AfterRestart_ShouldPersistAssignment() throws Exception {
        RestaurantStaff staff = (RestaurantStaff) store.authenticate("staff", DataStore.DEFAULT_PASSWORD);
        staff.setRestaurantId(null);
        store.updateUser(staff);

        new MenuService(store).assignRestaurant(staff, store.findRestaurantById("RES_2").orElseThrow());

        RestaurantStaff reloaded = (RestaurantStaff) openStore().authenticate("staff", DataStore.DEFAULT_PASSWORD);
        assertEquals("RES_2", reloaded.getRestaurantId());
    }

    @Test
    void testLockUser_AfterRestart_ShouldStillBlockLogin() throws Exception {
        Admin admin = (Admin) store.authenticate("admin", DataStore.DEFAULT_PASSWORD);
        Customer customer = (Customer) store.authenticate("customer", DataStore.DEFAULT_PASSWORD);

        new AdminService(store).setUserLocked(admin, customer, true);

        DataStore restarted = openStore();
        assertThrows(AuthenticationException.class,
                () -> restarted.authenticate("customer", DataStore.DEFAULT_PASSWORD));
    }

    @Test
    void testRestaurantWorkflow_AfterRestart_ShouldPersistReadyAndRejectedStatus() throws Exception {
        Order ready = placeReadyOrder();
        Customer customer = ready.getCustomer();
        Restaurant restaurant = ready.getRestaurant();
        Cart cart = new Cart();
        cart.addItem(restaurant.getMenu().findItem("ITEM_2"), 1);
        Order rejected = orderService.placeOrder(customer, restaurant, cart, null);
        orderService.rejectOrder(rejected);

        DataStore restarted = openStore();
        assertEquals(Order.STATUS_READY, restarted.findOrderById(ready.getOrderId()).orElseThrow().getStatus());
        assertEquals(Order.STATUS_CANCELLED, restarted.findOrderById(rejected.getOrderId()).orElseThrow().getStatus());
    }

    @Test
    void testDeliverOrder_AfterRestart_ShouldPersistDriverAndAvailability() throws Exception {
        Order order = placeReadyOrder();
        Driver driver = (Driver) store.authenticate("driver", DataStore.DEFAULT_PASSWORD);
        orderService.setDriverAvailability(driver, true);

        orderService.deliverOrder(driver, order);

        DataStore restarted = openStore();
        Driver reloadedDriver = (Driver) restarted.authenticate("driver", DataStore.DEFAULT_PASSWORD);
        Order reloadedOrder = restarted.findOrderById(order.getOrderId()).orElseThrow();
        assertEquals(Order.STATUS_DELIVERING, reloadedOrder.getStatus());
        assertSame(reloadedDriver, reloadedOrder.getDriver());
        assertFalse(reloadedDriver.getAvailable());
        assertSame(reloadedOrder, new OrderService(restarted).getCurrentDelivery(reloadedDriver));
    }

    @Test
    void testCompleteDeliveryAndReview_AfterRestart_ShouldPersistStatusAvailabilityAndRating() throws Exception {
        Order order = placeDeliveredOrder();

        orderService.submitReview(order, 1, "Cold food");

        DataStore restarted = openStore();
        Driver reloadedDriver = (Driver) restarted.authenticate("driver", DataStore.DEFAULT_PASSWORD);
        Order reloadedOrder = restarted.findOrderById(order.getOrderId()).orElseThrow();
        assertEquals(Order.STATUS_DELIVERED, reloadedOrder.getStatus());
        assertTrue(reloadedDriver.getAvailable());
        assertEquals(1, reloadedOrder.getReview().getRating());
        assertEquals(1.0f, restarted.findRestaurantById("RES_1").orElseThrow().getRating());
    }

    @Test
    void testMenuService_AfterRestart_ShouldPersistAddUpdateAndRemove() throws Exception {
        MenuService menuService = new MenuService(store);
        Restaurant restaurant = store.findRestaurantById("RES_1").orElseThrow();

        MenuItem added = menuService.addMenuItem(restaurant, "Pho tron", "Dry pho", "55000", true);
        menuService.updateMenuItem(restaurant, "ITEM_2", "Pho ga dac biet", "Special", "60000", false);
        menuService.removeMenuItem(restaurant, "ITEM_3");

        Restaurant reloaded = openStore().findRestaurantById("RES_1").orElseThrow();
        assertEquals("Pho tron", reloaded.getMenu().findItem(added.getItemId()).getName());
        MenuItem updated = reloaded.getMenu().findItem("ITEM_2");
        assertEquals(60000, updated.getPrice());
        assertFalse(updated.isAvailable());
        assertTrue(reloaded.getMenu().getItems().stream().noneMatch(item -> item.getItemId().equals("ITEM_3")));
    }

    @Test
    void testAdminRestaurants_AfterRestart_ShouldPersistAddAndDeleteWithOrderHistory() throws Exception {
        AdminService adminService = new AdminService(store);
        Restaurant added = adminService.addRestaurant("Com Tam", "5 Giai Phong");
        placeDeliveredOrder();
        Restaurant res1 = store.findRestaurantById("RES_1").orElseThrow();

        adminService.deleteRestaurant(res1);

        DataStore restarted = openStore();
        assertTrue(restarted.findRestaurantById(added.getRestaurantId()).isPresent());
        assertTrue(restarted.findRestaurantById("RES_1").isEmpty());
        assertTrue(restarted.getOrders().isEmpty());
        RestaurantStaff staff = (RestaurantStaff) restarted.authenticate("staff", DataStore.DEFAULT_PASSWORD);
        assertFalse(staff.hasRestaurant());
    }

    @Test
    void testDeleteUsers_WithDeliveredOrders_ShouldPersistAcrossRestart() throws Exception {
        Order order = placeDeliveredOrder();
        Admin admin = (Admin) store.authenticate("admin", DataStore.DEFAULT_PASSWORD);
        AdminService adminService = new AdminService(store);

        adminService.deleteUser(admin, order.getDriver());

        DataStore afterDriverDeleted = openStore();
        assertTrue(afterDriverDeleted.findUserByUsername("driver").isEmpty());
        assertNull(afterDriverDeleted.findOrderById(order.getOrderId()).orElseThrow().getDriver());

        adminService.deleteUser(admin, order.getCustomer());

        DataStore afterCustomerDeleted = openStore();
        assertTrue(afterCustomerDeleted.findUserByUsername("customer").isEmpty());
        assertTrue(afterCustomerDeleted.findOrderById(order.getOrderId()).isEmpty());
    }

    @Test
    void testRemoveThenAddMenuItem_AfterRestart_ShouldNotReuseIdOrChangeOrderHistory() throws Exception {
        Customer customer = (Customer) store.authenticate("customer", DataStore.DEFAULT_PASSWORD);
        Restaurant restaurant = store.findRestaurantById("RES_2").orElseThrow();
        Cart cart = new Cart();
        cart.addItem(restaurant.getMenu().findItem("ITEM_6"), 1);
        Order order = orderService.placeOrder(customer, restaurant, cart, null);
        MenuService menuService = new MenuService(store);

        menuService.removeMenuItem(restaurant, "ITEM_6");
        MenuItem added = menuService.addMenuItem(restaurant, "Banh mi", "Bread", "20000", true);

        assertNotEquals("ITEM_6", added.getItemId());
        Order reloaded = openStore().findOrderById(order.getOrderId()).orElseThrow();
        assertEquals("Tra da", reloaded.getItems().get(0).getItemName());
    }

    @Test
    void testRenameMenuItem_AfterRestart_ShouldKeepOriginalNameInOrderHistory() throws Exception {
        Order order = placeReadyOrder();
        Restaurant restaurant = order.getRestaurant();

        new MenuService(store).updateMenuItem(restaurant, "ITEM_1", "Pho bo moi", "New", "70000", true);

        assertEquals("Pho bo", order.getItems().get(0).getItemName());
        Order reloaded = openStore().findOrderById(order.getOrderId()).orElseThrow();
        assertEquals("Pho bo", reloaded.getItems().get(0).getItemName());
        assertEquals(45000, reloaded.getItems().get(0).getUnitPrice());
    }

    @Test
    void testDeleteVoucher_UsedByOrder_ShouldThrowAndKeepVoucher() throws Exception {
        Order order = placeReadyOrder();
        Customer customer = order.getCustomer();
        Restaurant restaurant = order.getRestaurant();
        Cart cart = new Cart();
        cart.addItem(restaurant.getMenu().findItem("ITEM_2"), 1);
        Order withVoucher = orderService.placeOrder(customer, restaurant, cart, null);
        orderService.applyVoucher(withVoucher, "WELCOME10");

        assertThrows(IllegalStateException.class, () -> store.deleteVoucher("welcome10"));
        assertTrue(openStore().findVoucherByCode("WELCOME10").isPresent());
    }

    @Test
    void testOpen_DatabaseCreatedWithOldSchema_ShouldAddMissingColumns() throws Exception {
        DatabaseManager oldDb = DatabaseManager.forFile(tempDir.resolve("old.db"));
        oldDb.execute(conn -> {
            try (Statement stmt = conn.createStatement()) {
                stmt.execute("CREATE TABLE users (user_id TEXT PRIMARY KEY, user_type TEXT NOT NULL, "
                        + "username TEXT NOT NULL UNIQUE COLLATE NOCASE, password_hash TEXT NOT NULL, "
                        + "email TEXT NOT NULL DEFAULT '', phone TEXT NOT NULL DEFAULT '', delivery_address TEXT, "
                        + "staff_id TEXT, staff_role TEXT, vehicle_number TEXT, "
                        + "driver_available INTEGER NOT NULL DEFAULT 0, admin_level INTEGER NOT NULL DEFAULT 0)");
                stmt.execute("CREATE TABLE orders (order_id TEXT PRIMARY KEY, order_date TEXT NOT NULL, "
                        + "customer_id TEXT NOT NULL, restaurant_id TEXT NOT NULL, delivery_address TEXT NOT NULL, "
                        + "status TEXT NOT NULL, voucher_code TEXT)");
                stmt.execute("INSERT INTO users (user_id, user_type, username, password_hash) "
                        + "VALUES ('USER_900', 'CUSTOMER', 'legacy', 'x:y')");
            }
        });

        DataStore migrated = new DataStore(DatabaseManager.forFile(tempDir.resolve("old.db")));

        assertTrue(migrated.findUserByUsername("legacy").isPresent());
        assertFalse(migrated.findUserByUsername("legacy").orElseThrow().isLocked());
        boolean hasDriverColumn = migrated.getDatabaseManager().query(conn -> {
            try (Statement stmt = conn.createStatement();
                 ResultSet rs = stmt.executeQuery("PRAGMA table_info(orders)")) {
                while (rs.next()) {
                    if ("driver_id".equals(rs.getString("name"))) {
                        return true;
                    }
                }
                return false;
            }
        });
        assertTrue(hasDriverColumn);
    }
}
