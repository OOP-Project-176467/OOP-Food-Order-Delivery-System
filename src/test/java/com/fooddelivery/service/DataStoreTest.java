package com.fooddelivery.service;

import com.fooddelivery.exception.AuthenticationException;
import com.fooddelivery.exception.UserAlreadyExistsException;
import com.fooddelivery.model.payment.Voucher;
import com.fooddelivery.model.user.Admin;
import com.fooddelivery.model.user.Chef;
import com.fooddelivery.model.user.Customer;
import com.fooddelivery.model.user.Driver;
import com.fooddelivery.model.user.Manager;
import com.fooddelivery.model.user.RestaurantStaff;
import com.fooddelivery.model.user.Staff;
import com.fooddelivery.model.user.User;
import com.fooddelivery.util.PasswordUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

class DataStoreTest {
    private DataStore dataStore;

    @BeforeEach
    void setUp() {
        dataStore = new DataStore();
    }

    @Test
    void testMockData_NewDataStore_ShouldHaveCustomerManagerDriverAdminAndManagedRestaurants() {
        assertEquals(1, dataStore.getUsers().stream().filter(u -> u instanceof Customer).count());
        assertEquals(1, dataStore.getUsers().stream().filter(u -> u instanceof Manager).count());
        assertEquals(0, dataStore.getUsers().stream().filter(u -> u instanceof Staff).count());
        assertEquals(0, dataStore.getUsers().stream().filter(u -> u instanceof Chef).count());
        assertEquals(1, dataStore.getUsers().stream().filter(u -> u instanceof Driver).count());
        assertEquals(1, dataStore.getUsers().stream().filter(u -> u instanceof Admin).count());

        Manager manager = (Manager) dataStore.findUserByUsername("manager").orElseThrow();
        assertEquals(2, dataStore.findRestaurantsByManager(manager).size());
    }

    @Test
    void testMockData_NewDataStore_ShouldHaveRestaurantsWithMenusAndVouchers() {
        assertFalse(dataStore.getRestaurants().isEmpty());
        dataStore.getRestaurants().forEach(r -> assertFalse(r.getMenu().getItems().isEmpty()));
        assertFalse(dataStore.getVouchers().isEmpty());
        assertTrue(dataStore.getOrders().isEmpty());
    }

    @Test
    void testAuthenticate_EachMockAccount_ShouldReturnMatchingRole() throws AuthenticationException {
        assertInstanceOf(Customer.class, dataStore.authenticate("customer", DataStore.DEFAULT_PASSWORD));
        assertInstanceOf(Manager.class, dataStore.authenticate("manager", DataStore.DEFAULT_PASSWORD));
        assertInstanceOf(Driver.class, dataStore.authenticate("driver", DataStore.DEFAULT_PASSWORD));
        assertInstanceOf(Admin.class, dataStore.authenticate("admin", DataStore.DEFAULT_PASSWORD));
    }

    @Test
    void testNextUsernameWithPrefix_ShouldUseSharedUserNumericId() {
        int nextId = dataStore.nextUserNumericId("staff");
        assertTrue(nextId > User.getUserCount());
        assertEquals("staff_" + nextId, dataStore.nextUsernameWithPrefix("staff"));
        assertEquals("chef_" + nextId, dataStore.nextUsernameWithPrefix("chef"));
    }

    @Test
    void testAuthenticate_UsernameWithDifferentCaseAndSpaces_ShouldSucceed() throws AuthenticationException {
        User user = dataStore.authenticate("  Customer ", DataStore.DEFAULT_PASSWORD);

        assertEquals("customer", user.getUserName());
    }

    @Test
    void testAuthenticate_WrongPassword_ShouldThrowAuthenticationException() {
        assertThrows(AuthenticationException.class, () -> dataStore.authenticate("customer", "wrong-password"));
    }

    @Test
    void testAuthenticate_UnknownUsername_ShouldThrowAuthenticationException() {
        assertThrows(AuthenticationException.class, () -> dataStore.authenticate("nobody", DataStore.DEFAULT_PASSWORD));
    }

    @Test
    void testRegisterUser_NewUsername_ShouldBeAbleToLogin() throws Exception {
        Customer newCustomer = new Customer("alice", PasswordUtil.hash("alice123"),
                "alice@mail.com", "0909999999", "Home");

        dataStore.registerUser(newCustomer);

        assertSame(newCustomer, dataStore.authenticate("alice", "alice123"));
    }

    @Test
    void testRegisterUser_DuplicateUsername_ShouldThrowUserAlreadyExists() {
        Driver duplicate = new Driver("CUSTOMER", PasswordUtil.hash("123456"),
                "dup@mail.com", "0908888888", "30A-99999");
        int sizeBefore = dataStore.getUsers().size();

        assertThrows(UserAlreadyExistsException.class, () -> dataStore.registerUser(duplicate));
        assertEquals(sizeBefore, dataStore.getUsers().size());
    }

    @Test
    void testRegisterUser_Null_ShouldThrowException() {
        assertThrows(IllegalArgumentException.class, () -> dataStore.registerUser(null));
    }

    @Test
    void testFindVoucherByCode_LowercaseAndMissingCode_ShouldReturnAccordingly() {
        assertTrue(dataStore.findVoucherByCode("welcome10").isPresent());
        assertTrue(dataStore.findVoucherByCode("NOPE").isEmpty());
    }

    @Test
    void testSaveVoucher_ExistingCode_ShouldUpdateInMemoryWithoutDuplicating() {
        int initialCount = dataStore.getVouchers().size();
        Voucher updated = new Voucher("welcome10", 25000, LocalDate.now().plusMonths(6));

        dataStore.saveVoucher(updated);

        assertEquals(initialCount, dataStore.getVouchers().size());
        assertEquals(25000, dataStore.findVoucherByCode("WELCOME10").orElseThrow().getDiscountAmount());
    }

    @Test
    void testFindRestaurantById_ExistingAndMissingId_ShouldReturnAccordingly() {
        assertTrue(dataStore.findRestaurantById("RES_1").isPresent());
        assertTrue(dataStore.findRestaurantById("RES_99").isEmpty());
    }

    @Test
    void testGetInstance_CalledTwice_ShouldReturnSameInstance() {
        assertSame(DataStore.getInstance(), DataStore.getInstance());
    }
}
