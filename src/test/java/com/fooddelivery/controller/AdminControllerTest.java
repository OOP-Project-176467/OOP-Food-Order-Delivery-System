package com.fooddelivery.controller;

import com.fooddelivery.model.user.Admin;
import com.fooddelivery.model.user.Customer;
import com.fooddelivery.model.user.Driver;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class AdminControllerTest {
    private final Customer customer = new Customer("alice", "h", "alice@mail.com", "0901", "Addr");
    private final Driver driver = new Driver("bob", "h", "bob@mail.com", "0902", "29A-1");
    private final Admin admin = new Admin("root", "h", "root@mail.com", "0903", 1);

    @Test
    void testMatchesRole_DriverFilter_ShouldOnlyMatchDrivers() {
        assertTrue(AdminController.matchesRole(driver, AdminController.ROLE_DRIVER));
        assertFalse(AdminController.matchesRole(customer, AdminController.ROLE_DRIVER));
        assertTrue(AdminController.matchesRole(admin, AdminController.ROLE_ALL));
    }

    @Test
    void testMatchesSearch_EmailOrUsernameIgnoringCase_ShouldMatch() {
        assertTrue(AdminController.matchesSearch(customer, " ALI "));
        assertTrue(AdminController.matchesSearch(driver, "bob@mail"));
        assertFalse(AdminController.matchesSearch(customer, "bob"));
        assertTrue(AdminController.matchesSearch(customer, ""));
    }
}
