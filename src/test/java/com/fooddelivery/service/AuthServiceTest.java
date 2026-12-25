package com.fooddelivery.service;

import com.fooddelivery.exception.AuthenticationException;
import com.fooddelivery.exception.InvalidInputException;
import com.fooddelivery.exception.UserAlreadyExistsException;
import com.fooddelivery.model.user.Customer;
import com.fooddelivery.model.user.Driver;
import com.fooddelivery.model.user.RestaurantStaff;
import com.fooddelivery.model.user.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class AuthServiceTest {
    private DataStore dataStore;
    private AuthService authService;

    @BeforeEach
    void setUp() {
        dataStore = new DataStore();
        authService = new AuthService(dataStore);
    }

    @Test
    void testValidateLoginInput_ValidCredentials_ShouldReturnNull() {
        assertNull(AuthService.validateLoginInput("alice", "secret123"));
    }

    @Test
    void testValidateLoginInput_BlankUsername_ShouldReturnErrorMessage() {
        assertNotNull(AuthService.validateLoginInput("   ", "secret123"));
    }

    @Test
    void testValidateLoginInput_EmptyPassword_ShouldReturnErrorMessage() {
        assertNotNull(AuthService.validateLoginInput("alice", ""));
    }

    @Test
    void testValidateRegistrationInput_ValidCustomer_ShouldReturnNull() {
        String result = AuthService.validateRegistrationInput(
                AuthService.ROLE_CUSTOMER,
                "alice",
                "alice@example.com",
                "0901234567",
                "123 Nguyen Trai, Hanoi",
                "secret123",
                "secret123"
        );

        assertNull(result);
    }

    @Test
    void testValidateRegistrationInput_ValidDriver_ShouldReturnNull() {
        String result = AuthService.validateRegistrationInput(
                AuthService.ROLE_DRIVER,
                "bob_driver",
                "bob@example.com",
                "+84901234567",
                "29A-12345",
                "secret123",
                "secret123"
        );

        assertNull(result);
    }

    @Test
    void testValidateRegistrationInput_ValidRestaurantStaff_ShouldReturnNull() {
        String result = AuthService.validateRegistrationInput(
                AuthService.ROLE_RESTAURANT_STAFF,
                "staff_01",
                "staff@restaurant.vn",
                "0912345678",
                "Manager",
                "secret123",
                "secret123"
        );

        assertNull(result);
    }

    @Test
    void testValidateRegistrationInput_InvalidEmail_ShouldReturnErrorMessage() {
        String result = AuthService.validateRegistrationInput(
                AuthService.ROLE_CUSTOMER,
                "alice",
                "not-an-email",
                "0901234567",
                "123 Nguyen Trai",
                "secret123",
                "secret123"
        );

        assertNotNull(result);
    }

    @Test
    void testValidateRegistrationInput_InvalidPhone_ShouldReturnErrorMessage() {
        String result = AuthService.validateRegistrationInput(
                AuthService.ROLE_CUSTOMER,
                "alice",
                "alice@example.com",
                "12345",
                "123 Nguyen Trai",
                "secret123",
                "secret123"
        );

        assertNotNull(result);
    }

    @Test
    void testValidateRegistrationInput_ShortPassword_ShouldReturnErrorMessage() {
        String result = AuthService.validateRegistrationInput(
                AuthService.ROLE_CUSTOMER,
                "alice",
                "alice@example.com",
                "0901234567",
                "123 Nguyen Trai",
                "12345",
                "12345"
        );

        assertNotNull(result);
    }

    @Test
    void testValidateRegistrationInput_MismatchedConfirmPassword_ShouldReturnErrorMessage() {
        String result = AuthService.validateRegistrationInput(
                AuthService.ROLE_CUSTOMER,
                "alice",
                "alice@example.com",
                "0901234567",
                "123 Nguyen Trai",
                "secret123",
                "different123"
        );

        assertNotNull(result);
    }

    @Test
    void testValidateRegistrationInput_MissingRoleSpecificField_ShouldReturnErrorMessage() {
        String result = AuthService.validateRegistrationInput(
                AuthService.ROLE_DRIVER,
                "bob",
                "bob@example.com",
                "0901234567",
                "   ",
                "secret123",
                "secret123"
        );

        assertNotNull(result);
        assertTrue(result.contains("vehicle number"));
    }

    @Test
    void testLogin_ValidSeededCredentials_ShouldReturnUser() throws Exception {
        User user = authService.login("  customer ", DataStore.DEFAULT_PASSWORD);

        assertInstanceOf(Customer.class, user);
        assertEquals("customer", user.getUserName());
    }

    @Test
    void testLogin_BlankUsername_ShouldThrowInvalidInput() {
        assertThrows(InvalidInputException.class, () -> authService.login("  ", "123456"));
    }

    @Test
    void testLogin_WrongPassword_ShouldThrowAuthenticationException() {
        assertThrows(AuthenticationException.class, () -> authService.login("customer", "wrongpass"));
    }

    @Test
    void testRegister_ValidUsersForEachRole_ShouldPersistAndAllowLogin() throws Exception {
        User customer = authService.register(
                AuthService.ROLE_CUSTOMER, "new_cust", "cust@test.com", "0901111111", "10 Street", "secret123", "secret123"
        );
        User driver = authService.register(
                AuthService.ROLE_DRIVER, "new_drv", "drv@test.com", "0902222222", "29B-99999", "secret123", "secret123"
        );
        User staff = authService.register(
                AuthService.ROLE_RESTAURANT_STAFF, "new_stf", "stf@test.com", "0903333333", "Chef", "secret123", "secret123"
        );

        assertInstanceOf(Customer.class, customer);
        assertInstanceOf(Driver.class, driver);
        assertInstanceOf(RestaurantStaff.class, staff);
        assertSame(customer, authService.login("new_cust", "secret123"));
        assertSame(driver, authService.login("new_drv", "secret123"));
        assertSame(staff, authService.login("new_stf", "secret123"));
    }

    @Test
    void testRegister_DuplicateUsername_ShouldThrowUserAlreadyExists() {
        assertThrows(UserAlreadyExistsException.class, () -> authService.register(
                AuthService.ROLE_CUSTOMER, "customer", "dup@test.com", "0901111111", "Addr", "secret123", "secret123"
        ));
    }

    @Test
    void testRegister_InvalidInput_ShouldThrowInvalidInput() {
        assertThrows(InvalidInputException.class, () -> authService.register(
                AuthService.ROLE_CUSTOMER, "alice", "bad-email", "0901111111", "Addr", "secret123", "secret123"
        ));
    }
}
