package com.fooddelivery.controller;

import com.fooddelivery.model.user.Admin;
import com.fooddelivery.model.user.Customer;
import com.fooddelivery.model.user.Driver;
import com.fooddelivery.model.user.RestaurantStaff;
import com.fooddelivery.util.SceneManager;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class AuthControllerTest {

    @Test
    void testGetHomeView_EachUserRole_ShouldReturnExpectedView() {
        Customer customer = new Customer("alice", "h", "a@x.com", "0901000001", "Addr");
        RestaurantStaff staff = new RestaurantStaff("staff1", "h", "s@x.com", "0901000002", "Manager");
        Driver driver = new Driver("drv1", "h", "d@x.com", "0901000003", "29A-12345");
        Admin admin = new Admin("adm1", "h", "ad@x.com", "0901000004", 1);

        assertEquals(SceneManager.CUSTOMER_MAIN_VIEW, AuthController.getHomeView(customer));
        assertEquals(SceneManager.STAFF_VIEW, AuthController.getHomeView(staff));
        assertEquals(SceneManager.DRIVER_VIEW, AuthController.getHomeView(driver));
        assertEquals(SceneManager.ADMIN_VIEW, AuthController.getHomeView(admin));
    }
}
