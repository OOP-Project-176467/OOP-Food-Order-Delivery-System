package com.fooddelivery.model.user;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

public class UserTest {

    @Test
    void TestCreateUserId() {
        Customer A = new Customer();
        Driver B = new Driver();
        RestaurantStaff C = new RestaurantStaff();
        Admin D = new Admin();

        assertTrue(A.getUserId().matches("USER_\\d+"));
        int startId = Integer.parseInt(A.getUserId().split("_")[1]);

        assertEquals("USER_" + (startId + 1), B.getUserId());
        assertEquals("USER_" + (startId + 2), C.getUserId());
        assertEquals("USER_" + (startId + 3), D.getUserId());
    }

    @Test
    void TestGetRole() {
        Customer A = new Customer();
        Driver B = new Driver();
        RestaurantStaff C = new RestaurantStaff();
        Admin D = new Admin();

        assertEquals("Customer", A.getRole());
        assertEquals("Driver", B.getRole());
        assertEquals("Restaurant Staff Not Modified", C.getRole());
        assertEquals("Admin", D.getRole());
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
        RestaurantStaff A = new RestaurantStaff("hoangDz", "123456", "daohuyhoang@gmail.com", "0123456789", "Not Given");

        assertEquals("hoangDz", A.getUserName());
        assertEquals("123456", A.getPasswordHash());
        assertEquals("daohuyhoang@gmail.com", A.getEmail());
        assertEquals("0123456789", A.getPhone());
        assertEquals("Restaurant Not Given", A.getRole());
        assertTrue(A.getStaffId().matches("STAFF_\\d+"));
    }

    @Test
    void TestAdminGetter() {
        Admin A = new Admin("hoangDz", "123456", "daohuyhoang@gmail.com", "0123456789", 12);

        assertEquals("hoangDz", A.getUserName());
        assertEquals("123456", A.getPasswordHash());
        assertEquals("daohuyhoang@gmail.com", A.getEmail());
        assertEquals("0123456789", A.getPhone());
        assertEquals(12, A.getAdminLevel());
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
        RestaurantStaff A = new RestaurantStaff();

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

        assertEquals("Restaurant Staff Not Modified", A.getRole());
        A.setRole("Director");
        assertEquals("Restaurant Director", A.getRole());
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


        assertEquals(0, A.getAdminLevel());
        A.setAdminLevel(11);
        assertEquals(11, A.getAdminLevel());
    }
}

