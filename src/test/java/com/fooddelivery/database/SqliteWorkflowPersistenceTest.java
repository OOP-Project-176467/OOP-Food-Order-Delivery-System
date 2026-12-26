package com.fooddelivery.database;

import com.fooddelivery.exception.AuthenticationException;
import com.fooddelivery.model.order.Cart;
import com.fooddelivery.model.order.Order;
import com.fooddelivery.model.order.OrderStatus;
import com.fooddelivery.model.payment.ExternalPaymentGateway;
import com.fooddelivery.model.restaurant.MenuItem;
import com.fooddelivery.model.restaurant.Restaurant;
import com.fooddelivery.model.user.Admin;
import com.fooddelivery.model.user.Chef;
import com.fooddelivery.model.user.Customer;
import com.fooddelivery.model.user.Driver;
import com.fooddelivery.model.user.Manager;
import com.fooddelivery.model.user.RestaurantStaff;
import com.fooddelivery.model.user.Staff;
import com.fooddelivery.service.AdminService;
import com.fooddelivery.service.DataStore;
import com.fooddelivery.service.MenuService;
import com.fooddelivery.service.OrderService;
import com.fooddelivery.util.PasswordUtil;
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
        orderService.markOrderCooked(order);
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
    void testSeededManager_AfterRestart_ShouldOwnBothSampleRestaurants() throws Exception {
        DataStore restarted = openStore();
        Manager manager = (Manager) restarted.authenticate("manager", DataStore.DEFAULT_PASSWORD);

        assertEquals(2, new MenuService(restarted).findRestaurantsOf(manager).size());
        assertTrue(restarted.findRestaurantById("RES_1").orElseThrow().isManagedBy(manager));
        assertTrue(restarted.findRestaurantById("RES_2").orElseThrow().isManagedBy(manager));
    }

    @Test
    void testManagerCreateMultipleRestaurants_AfterRestart_ShouldPersistOwnership() throws Exception {
        Manager manager = (Manager) store.authenticate("manager", DataStore.DEFAULT_PASSWORD);
        MenuService menuService = new MenuService(store);

        Restaurant created = menuService.createRestaurant(manager, "Bun Bo Hue", "88 Bach Mai");

        DataStore restarted = openStore();
        Manager reloaded = (Manager) restarted.authenticate("manager", DataStore.DEFAULT_PASSWORD);
        assertEquals(3, new MenuService(restarted).findRestaurantsOf(reloaded).size());
        assertTrue(restarted.findRestaurantById(created.getRestaurantId()).orElseThrow().isManagedBy(reloaded));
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
        assertEquals(OrderStatus.WAITING_FOR_DRIVER, restarted.findOrderById(ready.getOrderId()).orElseThrow().getStatus());
        assertEquals(OrderStatus.CANCELLED, restarted.findOrderById(rejected.getOrderId()).orElseThrow().getStatus());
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
        assertEquals(OrderStatus.DELIVERING, reloadedOrder.getStatus());
        assertSame(reloadedDriver, reloadedOrder.getDriver());
        assertTrue(reloadedDriver.isAvailable());
        assertSame(reloadedOrder, new OrderService(restarted).getCurrentDelivery(reloadedDriver));
    }

    @Test
    void testCompleteDeliveryAndReview_AfterRestart_ShouldPersistStatusAvailabilityAndRating() throws Exception {
        Order order = placeDeliveredOrder();

        orderService.submitReview(order, 1, "Cold food");

        DataStore restarted = openStore();
        Driver reloadedDriver = (Driver) restarted.authenticate("driver", DataStore.DEFAULT_PASSWORD);
        Order reloadedOrder = restarted.findOrderById(order.getOrderId()).orElseThrow();
        assertEquals(OrderStatus.DELIVERED, reloadedOrder.getStatus());
        assertTrue(reloadedDriver.isAvailable());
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
    void testManagerCreateAndAssignRestaurant_AfterRestart_ShouldPersistRestaurantAndLink() throws Exception {
        Manager newManager = new Manager("mgr_new", PasswordUtil.hash("123456"), "mn@mail.com", "0909000111");
        store.registerUser(newManager);
        MenuService menuService = new MenuService(store);

        Restaurant created = menuService.createRestaurant(newManager, "Com Tam", "5 Giai Phong");

        DataStore restarted = openStore();
        Restaurant reloadedRestaurant = restarted.findRestaurantById(created.getRestaurantId()).orElseThrow();
        Manager reloadedManager = assertInstanceOf(Manager.class, restarted.authenticate("mgr_new", "123456"));
        assertTrue(reloadedRestaurant.isManagedBy(reloadedManager));
        assertEquals(1, new MenuService(restarted).findRestaurantsOf(reloadedManager).size());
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
                stmt.execute("INSERT INTO users (user_id, user_type, username, password_hash, staff_id, staff_role) "
                        + "VALUES ('USER_901', 'RESTAURANT_STAFF', 'legacy_mgr', 'x:y', 'STAFF_90', 'Manager')");
                stmt.execute("INSERT INTO users (user_id, user_type, username, password_hash, staff_id, staff_role) "
                        + "VALUES ('USER_902', 'RESTAURANT_STAFF', 'legacy_chef', 'x:y', 'STAFF_91', 'Chef')");
                stmt.execute("INSERT INTO users (user_id, user_type, username, password_hash, staff_id, staff_role) "
                        + "VALUES ('USER_903', 'RESTAURANT_STAFF', 'legacy_staff', 'x:y', 'STAFF_92', 'Cashier')");
            }
        });

        DataStore migrated = new DataStore(DatabaseManager.forFile(tempDir.resolve("old.db")));

        assertTrue(migrated.findUserByUsername("legacy").isPresent());
        assertFalse(migrated.findUserByUsername("legacy").orElseThrow().isLocked());
        assertInstanceOf(Manager.class, migrated.findUserByUsername("legacy_mgr").orElseThrow());
        assertInstanceOf(Chef.class, migrated.findUserByUsername("legacy_chef").orElseThrow());
        assertInstanceOf(Staff.class, migrated.findUserByUsername("legacy_staff").orElseThrow());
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
