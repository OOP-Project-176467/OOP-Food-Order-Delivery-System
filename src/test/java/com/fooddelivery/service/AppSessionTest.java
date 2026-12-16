package com.fooddelivery.service;

import com.fooddelivery.model.user.Customer;
import com.fooddelivery.model.user.Driver;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class AppSessionTest {
    private AppSession session;
    private Customer customer;
    private Driver driver;

    @BeforeEach
    void setUp() {
        session = new AppSession();
        customer = new Customer("customer", "hash", "c@mail.com", "0901000001", "Home");
        driver = new Driver("driver", "hash", "d@mail.com", "0901000003", "29A-12345");
    }

    @Test
    void testIsLoggedIn_NewSession_ShouldReturnFalse() {
        assertFalse(session.isLoggedIn());
        assertNull(session.getCurrentUser());
        assertNull(session.getCurrentCart());
    }

    @Test
    void testLogin_Customer_ShouldStoreUserAndCreateCart() {
        session.login(customer);

        assertTrue(session.isLoggedIn());
        assertSame(customer, session.getCurrentUser());
        assertNotNull(session.getCurrentCart());
    }

    @Test
    void testLogin_NonCustomer_ShouldNotCreateCart() {
        session.login(driver);

        assertSame(driver, session.getCurrentUser());
        assertNull(session.getCurrentCart());
    }

    @Test
    void testLogin_Null_ShouldThrowException() {
        assertThrows(IllegalArgumentException.class, () -> session.login(null));
    }

    @Test
    void testLogout_LoggedInCustomer_ShouldClearUserAndCart() {
        session.login(customer);

        session.logout();

        assertFalse(session.isLoggedIn());
        assertNull(session.getCurrentCart());
    }
}
