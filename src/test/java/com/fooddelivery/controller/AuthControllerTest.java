package com.fooddelivery.controller;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class AuthControllerTest {

    @Test
    void testValidateLoginInput_ValidCredentials_ShouldReturnNull() {
        String result = AuthController.validateLoginInput("alice", "secret123");

        assertNull(result);
    }

    @Test
    void testValidateLoginInput_BlankUsername_ShouldReturnErrorMessage() {
        String result = AuthController.validateLoginInput("   ", "secret123");

        assertNotNull(result);
    }

    @Test
    void testValidateLoginInput_EmptyPassword_ShouldReturnErrorMessage() {
        String result = AuthController.validateLoginInput("alice", "");

        assertNotNull(result);
    }

    @Test
    void testValidateRegistrationInput_ValidCustomer_ShouldReturnNull() {
        String result = AuthController.validateRegistrationInput(
                AuthController.ROLE_CUSTOMER,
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
        String result = AuthController.validateRegistrationInput(
                AuthController.ROLE_DRIVER,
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
        String result = AuthController.validateRegistrationInput(
                AuthController.ROLE_RESTAURANT_STAFF,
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
        String result = AuthController.validateRegistrationInput(
                AuthController.ROLE_CUSTOMER,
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
        String result = AuthController.validateRegistrationInput(
                AuthController.ROLE_CUSTOMER,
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
        String result = AuthController.validateRegistrationInput(
                AuthController.ROLE_CUSTOMER,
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
        String result = AuthController.validateRegistrationInput(
                AuthController.ROLE_CUSTOMER,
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
        String result = AuthController.validateRegistrationInput(
                AuthController.ROLE_DRIVER,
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
}
