package com.fooddelivery.model.user;

import org.junit.jupiter.api.Test;

import java.lang.reflect.Modifier;

import static org.junit.jupiter.api.Assertions.*;

public class UserTest {

    @Test
    void testRestaurantStaff_ShouldBeAbstractWithSubclasses() {
        assertTrue(Modifier.isAbstract(RestaurantStaff.class.getModifiers()));
        assertTrue(RestaurantStaff.class.isAssignableFrom(Staff.class));
        assertTrue(RestaurantStaff.class.isAssignableFrom(Chef.class));
        assertTrue(RestaurantStaff.class.isAssignableFrom(Manager.class));
    }

    @Test
    void TestCreateUserId() {
        Customer A = new Customer();
        Driver B = new Driver();
        Staff C = new Staff();
        Chef D = new Chef();
        Manager E = new Manager();
        Admin F = new Admin();

        assertTrue(A.getUserId().matches("USER_\\d+"));
        int startId = Integer.parseInt(A.getUserId().split("_")[1]);

        assertEquals("USER_" + (startId + 1), B.getUserId());
        assertEquals("USER_" + (startId + 2), C.getUserId());
        assertEquals("USER_" + (startId + 3), D.getUserId());
        assertEquals("USER_" + (startId + 4), E.getUserId());
        assertEquals("USER_" + (startId + 5), F.getUserId());
    }

    @Test
    void TestGetRole() {
        Customer A = new Customer();
        Driver B = new Driver();
        Staff C = new Staff();
        Chef D = new Chef();
        Manager E = new Manager();
        Admin F = new Admin();

        assertEquals("Customer", A.getRole());
        assertEquals("Driver", B.getRole());
        assertEquals("Restaurant Staff", C.getRole());
        assertEquals("Restaurant Chef", D.getRole());
        assertEquals("Restaurant Manager", E.getRole());
        assertEquals("Admin", F.getRole());
    }

    @Test
    void testRoleCapabilities_StaffChefManager_ShouldFollowPolymorphicPermissions() {
        Staff staff = new Staff();
        Chef chef = new Chef();
        Manager manager = new Manager();

        assertEquals(User.TYPE_STAFF, staff.getUserType());
        assertEquals("Staff", staff.getStaffRole());
        assertTrue(staff.canAcceptOrRejectOrder());
        assertTrue(staff.canConfirmCookedOrder());
        assertTrue(staff.canRequestMenuChange());
        assertFalse(staff.canMarkCookingDone());
        assertFalse(staff.canManageMenu());
        assertFalse(staff.canManageStaff());
        assertFalse(staff.canCreateRestaurant());

        assertEquals(User.TYPE_CHEF, chef.getUserType());
        assertEquals("Chef", chef.getStaffRole());
        assertFalse(chef.canAcceptOrRejectOrder());
        assertFalse(chef.canConfirmCookedOrder());
        assertTrue(chef.canMarkCookingDone());
        assertTrue(chef.canRequestMenuChange());
        assertFalse(chef.canManageMenu());
        assertFalse(chef.canManageStaff());
        assertFalse(chef.canCreateRestaurant());

        assertEquals(User.TYPE_MANAGER, manager.getUserType());
        assertEquals("Manager", manager.getStaffRole());
        assertFalse(manager.canAcceptOrRejectOrder());
        assertFalse(manager.canMarkCookingDone());
        assertFalse(manager.canConfirmCookedOrder());
        assertFalse(manager.canRequestMenuChange());
        assertTrue(manager.canManageMenu());
        assertTrue(manager.canManageStaff());
        assertTrue(manager.canCreateRestaurant());
    }

    @Test
    void TestCustomerGetter() {
        Customer A = new Customer("hoangDz", "123456", "daohuyhoang@gmail.com", "0123456789", "Not Given");

        assertEquals("hoangDz", A.getUserName());
        assertEquals("123456", A.getPasswordHash());
        assertEquals("daohuyhoang@gmail.com", A.getEmail());
        assertEquals("0123456789", A.getPhone());
        assertEquals("Not Given", A.getDeliveryAddress());
    }

    @Test
    void TestDriverGetter() {
        Driver A = new Driver("hoangDz", "123456", "daohuyhoang@gmail.com", "0123456789", "Not Given");

        assertEquals("hoangDz", A.getUserName());
        assertEquals("123456", A.getPasswordHash());
        assertEquals("daohuyhoang@gmail.com", A.getEmail());
        assertEquals("0123456789", A.getPhone());
        assertEquals("Not Given", A.getVehicleNumber());
    }

    @Test
    void TestRestaurantStaffGetter() {
        RestaurantStaff staff = new Staff("staff_1", "123456", "staff@gmail.com", "0123456789", "RES_1");
        RestaurantStaff chef = new Chef("chef_1", "123456", "chef@gmail.com", "0123456788", "RES_1");
        RestaurantStaff manager = new Manager("hoangDz", "123456", "daohuyhoang@gmail.com", "0123456789");

        assertEquals("staff_1", staff.getUserName());
        assertEquals("Restaurant Staff", staff.getRole());
        assertEquals(staff.getUserId(), staff.getStaffId());
        assertEquals("RES_1", staff.getRestaurantId());

        assertEquals("chef_1", chef.getUserName());
        assertEquals("Restaurant Chef", chef.getRole());
        assertEquals(chef.getUserId(), chef.getStaffId());

        assertEquals("hoangDz", manager.getUserName());
        assertEquals("123456", manager.getPasswordHash());
        assertEquals("daohuyhoang@gmail.com", manager.getEmail());
        assertEquals("0123456789", manager.getPhone());
        assertEquals("Restaurant Manager", manager.getRole());
        assertEquals(manager.getUserId(), manager.getStaffId());
        assertTrue(manager.canViewReviews());
        assertFalse(staff.canViewReviews());
        assertFalse(chef.canViewReviews());
    }

    @Test
    void TestAdminGetter() {
        Admin A = new Admin("hoangDz", "123456", "daohuyhoang@gmail.com", "0123456789");

        assertEquals("hoangDz", A.getUserName());
        assertEquals("123456", A.getPasswordHash());
        assertEquals("daohuyhoang@gmail.com", A.getEmail());
        assertEquals("0123456789", A.getPhone());
        assertEquals("Admin", A.getRole());
        assertFalse(A.canBeManagedByAdmin());
    }

    @Test
    void TestUserSetter() {
        User A = new Customer();

        assertEquals("Unknown", A.getUserName());
        A.setUsername("hoangDz");
        assertEquals("hoangDz", A.getUserName());

        assertEquals("", A.getPasswordHash());
        A.setPasswordHash("123456");
        assertEquals("123456", A.getPasswordHash());

        assertEquals("", A.getEmail());
        A.setEmail("daohuyhoang@gmail.com");
        assertEquals("daohuyhoang@gmail.com", A.getEmail());

        assertEquals("", A.getPhone());
        A.setPhone("111222333");
        assertEquals("111222333", A.getPhone());
    }

    @Test
    void TestCustomerSetter() {
        Customer A = new Customer();

        assertEquals("Unknown", A.getUserName());
        A.setUsername("hoangDz");
        assertEquals("hoangDz", A.getUserName());

        assertEquals("", A.getPasswordHash());
        A.setPasswordHash("123456");
        assertEquals("123456", A.getPasswordHash());

        assertEquals("", A.getEmail());
        A.setEmail("daohuyhoang@gmail.com");
        assertEquals("daohuyhoang@gmail.com", A.getEmail());

        assertEquals("", A.getPhone());
        A.setPhone("111222333");
        assertEquals("111222333", A.getPhone());

        assertEquals("", A.getDeliveryAddress());
        A.setDeliveryAddress("Home");
        assertEquals("Home", A.getDeliveryAddress());
    }

    @Test
    void TestDriverSetter() {
        Driver A = new Driver();

        assertEquals("Unknown", A.getUserName());
        A.setUsername("hoangDz");
        assertEquals("hoangDz", A.getUserName());

        assertEquals("", A.getPasswordHash());
        A.setPasswordHash("123456");
        assertEquals("123456", A.getPasswordHash());

        assertEquals("", A.getEmail());
        A.setEmail("daohuyhoang@gmail.com");
        assertEquals("daohuyhoang@gmail.com", A.getEmail());

        assertEquals("", A.getPhone());
        A.setPhone("111222333");
        assertEquals("111222333", A.getPhone());

        assertEquals("", A.getVehicleNumber());
        A.setVehicleNumber("Home");
        assertEquals("Home", A.getVehicleNumber());
    }

    @Test
    void TestStaffSetter() {
        RestaurantStaff A = new Manager();

        assertEquals("Unknown", A.getUserName());
        A.setUsername("hoangDz");
        assertEquals("hoangDz", A.getUserName());

        assertEquals("", A.getPasswordHash());
        A.setPasswordHash("123456");
        assertEquals("123456", A.getPasswordHash());

        assertEquals("", A.getEmail());
        A.setEmail("daohuyhoang@gmail.com");
        assertEquals("daohuyhoang@gmail.com", A.getEmail());

        assertEquals("", A.getPhone());
        A.setPhone("111222333");
        assertEquals("111222333", A.getPhone());

        assertFalse(A.hasRestaurant());
        A.setRestaurantId("RES_1");
        assertTrue(A.hasRestaurant());
        assertEquals("RES_1", A.getRestaurantId());
    }

    @Test
    void TestAdminSetter() {
        Admin A = new Admin();

        assertEquals("Unknown", A.getUserName());
        A.setUsername("hoangDz");
        assertEquals("hoangDz", A.getUserName());

        assertEquals("", A.getPasswordHash());
        A.setPasswordHash("123456");
        assertEquals("123456", A.getPasswordHash());

        assertEquals("", A.getEmail());
        A.setEmail("daohuyhoang@gmail.com");
        assertEquals("daohuyhoang@gmail.com", A.getEmail());

        assertEquals("", A.getPhone());
        A.setPhone("111222333");
        assertEquals("111222333", A.getPhone());
    }
}
