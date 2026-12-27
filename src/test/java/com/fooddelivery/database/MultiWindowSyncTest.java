package com.fooddelivery.database;

import com.fooddelivery.exception.AuthenticationException;
import com.fooddelivery.exception.InvalidOperationException;
import com.fooddelivery.exception.UserAlreadyExistsException;
import com.fooddelivery.model.order.Cart;
import com.fooddelivery.model.order.Order;
import com.fooddelivery.model.order.OrderStatus;
import com.fooddelivery.model.payment.ExternalPaymentGateway;
import com.fooddelivery.model.restaurant.MenuChangeRequest;
import com.fooddelivery.model.restaurant.MenuItem;
import com.fooddelivery.model.restaurant.Restaurant;
import com.fooddelivery.model.user.Admin;
import com.fooddelivery.model.user.Chef;
import com.fooddelivery.model.user.Customer;
import com.fooddelivery.model.user.Driver;
import com.fooddelivery.model.user.Manager;
import com.fooddelivery.model.user.Staff;
import com.fooddelivery.model.user.User;
import com.fooddelivery.service.AdminService;
import com.fooddelivery.service.AuthService;
import com.fooddelivery.service.DataStore;
import com.fooddelivery.service.MenuService;
import com.fooddelivery.service.OrderService;
import com.fooddelivery.service.StaffManagementService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Verifies live synchronization when multiple independent application windows (separate DataStore
 * instances) stay open simultaneously against the same SQLite database file.
 */
class MultiWindowSyncTest {

    @TempDir
    Path tempDir;

    @Test
    void testMultiWindowFullOrderLifecycle_ShouldSyncLiveAcrossAllRoleWindows() throws Exception {
        Path dbFile = tempDir.resolve("multi_window_live.db");

        // Four independent windows opened at the same time on the same SQLite file.
        DataStore customerWindow = new DataStore(DatabaseManager.forFile(dbFile));
        DataStore managerStaffWindow = new DataStore(DatabaseManager.forFile(dbFile));
        DataStore chefWindow = new DataStore(DatabaseManager.forFile(dbFile));
        DataStore driverWindow = new DataStore(DatabaseManager.forFile(dbFile));

        OrderService customerOrders = new OrderService(customerWindow);
        OrderService staffOrders = new OrderService(managerStaffWindow);
        OrderService chefOrders = new OrderService(chefWindow);
        OrderService driverOrders = new OrderService(driverWindow);

        // Manager provisions Staff & Chef in managerStaffWindow; chefWindow must immediately see & login as Chef.
        Manager manager = (Manager) managerStaffWindow.authenticate("manager", DataStore.DEFAULT_PASSWORD);
        Restaurant managerRes = managerStaffWindow.findRestaurantById("RES_1").orElseThrow();
        StaffManagementService staffMgmt = new StaffManagementService(managerStaffWindow);
        Staff staff = staffMgmt.createStaffAccount(manager, managerRes, "", "");
        Chef provisionedChef = staffMgmt.createChefAccount(manager, managerRes, "", "");

        Chef chef = assertInstanceOf(Chef.class,
                chefWindow.authenticate(provisionedChef.getUserName(), DataStore.DEFAULT_PASSWORD));
        Restaurant chefRes = chefWindow.findRestaurantById("RES_1").orElseThrow();

        // 1. Customer places an order in customerWindow.
        Customer customer = (Customer) customerWindow.authenticate("customer", DataStore.DEFAULT_PASSWORD);
        Restaurant customerRes = customerWindow.findRestaurantById("RES_1").orElseThrow();
        Cart cart = new Cart();
        cart.addItem(customerRes.getMenu().findItem("ITEM_1"), 2);
        Order placed = customerOrders.checkoutOrder(
                customer, customerRes, cart, "123 Le Loi", "WELCOME10", new ExternalPaymentGateway("VNPay"));
        assertEquals(OrderStatus.CONFIRMED, placed.getStatus());

        // 2. Staff window sees the new order live and accepts it -> PREPARING.
        assertTrue(managerStaffWindow.syncFromDatabase());
        List<Order> incoming = staffOrders.getRestaurantOrdersForStaff(staff, managerRes, OrderService.FILTER_NEW);
        assertEquals(1, incoming.size());
        assertEquals(placed.getOrderId(), incoming.get(0).getOrderId());
        staffOrders.acceptOrder(staff, incoming.get(0));

        // 3. Chef window sees the order live in Kitchen Queue and marks it COOKED.
        List<Order> kitchen = chefOrders.getRestaurantOrdersForStaff(chef, chefRes, OrderService.FILTER_PREPARING);
        assertEquals(1, kitchen.size());
        assertEquals(placed.getOrderId(), kitchen.get(0).getOrderId());
        chefOrders.markOrderCooked(chef, kitchen.get(0));

        // 4. Staff window sees COOKED order live and confirms -> WAITING_FOR_DRIVER.
        List<Order> cooked = staffOrders.getRestaurantOrdersForStaff(staff, managerRes, OrderService.FILTER_COOKED);
        assertEquals(1, cooked.size());
        staffOrders.markOrderReady(staff, cooked.get(0));

        // 5. Driver window sees WAITING_FOR_DRIVER order live, accepts, and delivers it.
        Driver driver = (Driver) driverWindow.authenticate("driver", DataStore.DEFAULT_PASSWORD);
        driverOrders.setDriverAvailability(driver, true);
        List<Order> waiting = driverOrders.getWaitingOrdersForDriver();
        assertEquals(1, waiting.size());
        assertEquals(placed.getOrderId(), waiting.get(0).getOrderId());
        driverOrders.deliverOrder(driver, waiting.get(0));

        // Customer window sees DELIVERING and assigned driver live.
        Order trackedDelivering = customerOrders.getCustomerOrders(customer).get(0);
        assertEquals(OrderStatus.DELIVERING, trackedDelivering.getStatus());
        assertNotNull(trackedDelivering.getDriver());
        assertEquals(driver.getUserId(), trackedDelivering.getDriver().getUserId());

        // Driver completes delivery.
        driverOrders.completeDelivery(driver, waiting.get(0));

        // 6. Customer window sees DELIVERED live and submits a 5-star review.
        Order trackedDelivered = customerOrders.getCustomerOrders(customer).get(0);
        assertEquals(OrderStatus.DELIVERED, trackedDelivered.getStatus());
        customerOrders.submitReview(trackedDelivered, 5, "Arrived hot!");

        // Another window immediately sees the updated restaurant rating and review.
        Restaurant updatedRes = managerStaffWindow.findRestaurantById("RES_1").orElseThrow();
        assertEquals(5.0f, updatedRes.getRating(), 0.01f);
        assertEquals(1, managerStaffWindow.findReviewedOrdersByRestaurant("RES_1").size());
    }

    @Test
    void testConcurrentDriversAcceptingSameOrder_SecondWindowWithStaleOrderShouldFail() throws Exception {
        Path dbFile = tempDir.resolve("driver_race.db");
        DataStore setupWindow = new DataStore(DatabaseManager.forFile(dbFile));
        DataStore driverWindow1 = new DataStore(DatabaseManager.forFile(dbFile));
        DataStore driverWindow2 = new DataStore(DatabaseManager.forFile(dbFile));

        AuthService auth = new AuthService(setupWindow);
        Driver driver2 = (Driver) auth.register(
                AuthService.ROLE_DRIVER, "driver2", "d2@mail.com", "0901222333", "30B-88888", "123456", "123456");

        OrderService setupOrders = new OrderService(setupWindow);
        Customer customer = (Customer) setupWindow.authenticate("customer", DataStore.DEFAULT_PASSWORD);
        Restaurant res = setupWindow.findRestaurantById("RES_1").orElseThrow();
        Cart cart = new Cart();
        cart.addItem(res.getMenu().findItem("ITEM_1"), 1);
        Order order = setupOrders.placeOrder(customer, res, cart, null);
        setupOrders.acceptOrder(order);
        setupOrders.markOrderCooked(order);
        setupOrders.markOrderReady(order);

        OrderService svc1 = new OrderService(driverWindow1);
        OrderService svc2 = new OrderService(driverWindow2);
        Driver d1 = (Driver) driverWindow1.authenticate("driver", DataStore.DEFAULT_PASSWORD);
        Driver d2 = (Driver) driverWindow2.authenticate(driver2.getUserName(), "123456");
        svc1.setDriverAvailability(d1, true);
        svc2.setDriverAvailability(d2, true);

        // Both windows fetch the same WAITING_FOR_DRIVER order before either accepts.
        Order orderSeenByWindow1 = svc1.getWaitingOrdersForDriver().get(0);
        Order staleOrderSeenByWindow2 = svc2.getWaitingOrdersForDriver().get(0);

        // Driver 1 accepts first.
        svc1.deliverOrder(d1, orderSeenByWindow1);

        // Driver 2 clicks Accept with stale Order object -> must fail and NOT overwrite Driver 1.
        assertThrows(InvalidOperationException.class, () -> svc2.deliverOrder(d2, staleOrderSeenByWindow2));
        Order latest = driverWindow2.findOrderById(order.getOrderId()).orElseThrow();
        assertEquals(OrderStatus.DELIVERING, latest.getStatus());
        assertEquals(d1.getUserId(), latest.getDriver().getUserId());
    }

    @Test
    void testMenuChangeAndApprovalAcrossWindows_ShouldSyncToCustomerAndPreventDoubleApproval() throws Exception {
        Path dbFile = tempDir.resolve("menu_sync.db");
        DataStore managerWindow1 = new DataStore(DatabaseManager.forFile(dbFile));
        DataStore managerWindow2 = new DataStore(DatabaseManager.forFile(dbFile));
        DataStore chefWindow = new DataStore(DatabaseManager.forFile(dbFile));
        DataStore customerWindow = new DataStore(DatabaseManager.forFile(dbFile));

        Manager mgr1 = (Manager) managerWindow1.authenticate("manager", DataStore.DEFAULT_PASSWORD);
        Restaurant res1 = managerWindow1.findRestaurantById("RES_1").orElseThrow();
        Chef createdChef = new StaffManagementService(managerWindow1).createChefAccount(mgr1, res1, "", "");

        // Chef submits a menu update request in chefWindow.
        Chef chef = (Chef) chefWindow.authenticate(createdChef.getUserName(), DataStore.DEFAULT_PASSWORD);
        Restaurant chefRes = chefWindow.findRestaurantById("RES_1").orElseThrow();
        MenuService chefMenu = new MenuService(chefWindow);
        MenuChangeRequest req = chefMenu.requestUpdateMenuItem(
                chef, chefRes, "ITEM_1", "Pho bo dac biet", "Special beef pho", "65000", true, "New recipe");

        // Both manager windows see the pending request.
        MenuService mgrMenu1 = new MenuService(managerWindow1);
        MenuService mgrMenu2 = new MenuService(managerWindow2);
        Manager mgr2 = (Manager) managerWindow2.authenticate("manager", DataStore.DEFAULT_PASSWORD);
        MenuChangeRequest reqInWin1 = mgrMenu1.getMenuChangeRequests(res1, MenuService.REQUEST_FILTER_PENDING).get(0);
        MenuChangeRequest staleReqInWin2 = mgrMenu2.getMenuChangeRequests(
                managerWindow2.findRestaurantById("RES_1").orElseThrow(), MenuService.REQUEST_FILTER_PENDING).get(0);
        assertEquals(req.getRequestId(), reqInWin1.getRequestId());

        // Manager window 1 approves -> Manager window 2 cannot approve again.
        mgrMenu1.approveMenuChangeRequest(mgr1, reqInWin1);
        assertThrows(InvalidOperationException.class, () -> mgrMenu2.approveMenuChangeRequest(mgr2, staleReqInWin2));

        // Customer window sees updated menu item immediately without restarting.
        Restaurant customerRes = customerWindow.findRestaurantById("RES_1").orElseThrow();
        MenuItem updatedItem = customerRes.getMenu().findItem("ITEM_1");
        assertEquals("Pho bo dac biet", updatedItem.getName());
        assertEquals(65000, updatedItem.getPrice());
    }

    @Test
    void testAuthAndAdminLockSyncAcrossWindows_ShouldPreventDuplicateUsersAndEnforceLockImmediately() throws Exception {
        Path dbFile = tempDir.resolve("auth_admin_sync.db");
        DataStore windowA = new DataStore(DatabaseManager.forFile(dbFile));
        DataStore windowB = new DataStore(DatabaseManager.forFile(dbFile));
        DataStore adminWindow = new DataStore(DatabaseManager.forFile(dbFile));

        AuthService authA = new AuthService(windowA);
        AuthService authB = new AuthService(windowB);

        // Window A registers alice; Window B immediately detects duplicate username and generates unique ID for bob.
        User alice = authA.register(
                AuthService.ROLE_CUSTOMER, "alice", "alice@mail.com", "0901111111", "10 Hue St", "secret1", "secret1");
        assertThrows(UserAlreadyExistsException.class, () -> authB.register(
                AuthService.ROLE_CUSTOMER, "alice", "alice2@mail.com", "0902222222", "20 Hue St", "secret1", "secret1"));
        User bob = authB.register(
                AuthService.ROLE_CUSTOMER, "bob", "bob@mail.com", "0903333333", "30 Hue St", "secret1", "secret1");
        assertNotEquals(alice.getUserId(), bob.getUserId());

        // Admin window immediately sees alice and locks her -> Window B immediately blocks login.
        Admin admin = (Admin) adminWindow.authenticate("admin", DataStore.DEFAULT_PASSWORD);
        AdminService adminService = new AdminService(adminWindow);
        User aliceInAdmin = adminWindow.findUserByUsername("alice").orElseThrow();
        adminService.setUserLocked(admin, aliceInAdmin, true);

        assertThrows(AuthenticationException.class, () -> authB.login("alice", "secret1"));
    }

    @Test
    void testSyncFromDatabase_WhenUnchanged_ShouldReturnFalseAndKeepObjectIdentity() {
        Path dbFile = tempDir.resolve("noop_sync.db");
        DataStore store = new DataStore(DatabaseManager.forFile(dbFile));

        Restaurant before = store.findRestaurantById("RES_1").orElseThrow();
        assertFalse(store.syncFromDatabase());
        Restaurant after = store.findRestaurantById("RES_1").orElseThrow();
        assertSame(before, after);
    }
}
