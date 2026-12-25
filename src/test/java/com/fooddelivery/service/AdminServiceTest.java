package com.fooddelivery.service;

import com.fooddelivery.exception.AuthenticationException;
import com.fooddelivery.exception.InvalidInputException;
import com.fooddelivery.exception.InvalidOperationException;
import com.fooddelivery.model.order.Cart;
import com.fooddelivery.model.restaurant.Restaurant;
import com.fooddelivery.model.user.Admin;
import com.fooddelivery.model.user.Customer;
import com.fooddelivery.model.user.Driver;
import com.fooddelivery.model.user.RestaurantStaff;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class AdminServiceTest {
    private DataStore dataStore;
    private AdminService adminService;
    private Admin admin;
    private Customer customer;

    @BeforeEach
    void setUp() throws Exception {
        dataStore = new DataStore();
        adminService = new AdminService(dataStore);
        admin = (Admin) dataStore.authenticate("admin", DataStore.DEFAULT_PASSWORD);
        customer = (Customer) dataStore.authenticate("customer", DataStore.DEFAULT_PASSWORD);
    }

    @Test
    void testSetUserLocked_Customer_ShouldBlockLogin() throws Exception {
        adminService.setUserLocked(admin, customer, true);

        assertTrue(customer.isLocked());
        assertThrows(AuthenticationException.class,
                () -> dataStore.authenticate("customer", DataStore.DEFAULT_PASSWORD));
    }

    @Test
    void testSetUserLocked_Unlock_ShouldAllowLoginAgain() throws Exception {
        adminService.setUserLocked(admin, customer, true);
        adminService.setUserLocked(admin, customer, false);

        assertSame(customer, dataStore.authenticate("customer", DataStore.DEFAULT_PASSWORD));
    }

    @Test
    void testSetUserLocked_Self_ShouldThrowInvalidOperation() {
        assertThrows(InvalidOperationException.class, () -> adminService.setUserLocked(admin, admin, true));
        assertFalse(admin.isLocked());
    }

    @Test
    void testDeleteUser_Customer_ShouldBeRemoved() throws Exception {
        adminService.deleteUser(admin, customer);

        assertFalse(dataStore.getUsers().contains(customer));
        assertTrue(dataStore.findUserByUsername("customer").isEmpty());
    }

    @Test
    void testDeleteUser_OtherAdmin_ShouldThrowInvalidOperation() throws Exception {
        Admin other = new Admin("admin2", "hash", "a2@x.com", "0901000011", 1);
        dataStore.registerUser(other);

        assertThrows(InvalidOperationException.class, () -> adminService.deleteUser(admin, other));
        assertTrue(dataStore.getUsers().contains(other));
    }

    @Test
    void testDeleteUser_WithActiveOrder_ShouldThrowInvalidOperation() throws Exception {
        Restaurant restaurant = dataStore.findRestaurantById("RES_1").orElseThrow();
        Cart cart = new Cart();
        cart.addItem(restaurant.getMenu().findItem("ITEM_1"), 1);
        new OrderService(dataStore).placeOrder(customer, restaurant, cart, null);

        assertThrows(InvalidOperationException.class, () -> adminService.deleteUser(admin, customer));
        assertTrue(dataStore.getUsers().contains(customer));
    }

    @Test
    void testAddRestaurant_ValidInput_ShouldGetNextId() throws Exception {
        Restaurant restaurant = adminService.addRestaurant(" Com Tam ", " 5 Giai Phong ");

        assertEquals("RES_3", restaurant.getRestaurantId());
        assertEquals("Com Tam", restaurant.getName());
        assertTrue(dataStore.getRestaurants().contains(restaurant));
    }

    @Test
    void testAddRestaurant_BlankName_ShouldThrowInvalidInput() {
        assertThrows(InvalidInputException.class, () -> adminService.addRestaurant(" ", "Address"));
    }

    @Test
    void testAddRestaurant_DuplicateName_ShouldThrowInvalidInput() {
        assertThrows(InvalidInputException.class, () -> adminService.addRestaurant("pho ha noi", "Address"));
    }

    @Test
    void testDeleteRestaurant_NoActiveOrders_ShouldRemoveAndUnlinkStaff() throws Exception {
        Restaurant restaurant = dataStore.findRestaurantById("RES_1").orElseThrow();
        RestaurantStaff staff = (RestaurantStaff) dataStore.authenticate("staff", DataStore.DEFAULT_PASSWORD);

        adminService.deleteRestaurant(restaurant);

        assertTrue(dataStore.findRestaurantById("RES_1").isEmpty());
        assertFalse(staff.hasRestaurant());
    }

    @Test
    void testDeleteRestaurant_WithActiveOrder_ShouldThrowInvalidOperation() throws Exception {
        Restaurant restaurant = dataStore.findRestaurantById("RES_1").orElseThrow();
        Cart cart = new Cart();
        cart.addItem(restaurant.getMenu().findItem("ITEM_1"), 1);
        new OrderService(dataStore).placeOrder(customer, restaurant, cart, null);

        assertThrows(InvalidOperationException.class, () -> adminService.deleteRestaurant(restaurant));
        assertTrue(dataStore.getRestaurants().contains(restaurant));
    }

    @Test
    void testMatchesRoleAndSearch_Users_ShouldFilterCorrectly() throws Exception {
        Driver driver = (Driver) dataStore.authenticate("driver", DataStore.DEFAULT_PASSWORD);

        assertTrue(AdminService.matchesRole(driver, AdminService.ROLE_DRIVER));
        assertFalse(AdminService.matchesRole(customer, AdminService.ROLE_DRIVER));
        assertTrue(AdminService.matchesRole(admin, AdminService.ROLE_ALL));

        assertTrue(AdminService.matchesSearch(customer, " CUST "));
        assertTrue(AdminService.matchesSearch(driver, "driver@fooddelivery"));
        assertFalse(AdminService.matchesSearch(customer, "driver"));
        assertTrue(AdminService.matchesSearch(customer, ""));

        assertEquals(1, adminService.filterUsers(AdminService.ROLE_DRIVER, "driver").size());
        assertTrue(adminService.canManageUser(admin, customer));
        assertFalse(adminService.canManageUser(admin, admin));
    }
}
