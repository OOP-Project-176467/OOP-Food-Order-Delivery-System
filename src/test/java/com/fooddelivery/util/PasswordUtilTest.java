package com.fooddelivery.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PasswordUtilTest {

    @Test
    void testHash_SamePasswordTwice_ShouldProduceDifferentHashes() {
        assertNotEquals(PasswordUtil.hash("123456"), PasswordUtil.hash("123456"));
    }

    @Test
    void testHash_Password_ShouldNotContainPlainText() {
        assertFalse(PasswordUtil.hash("secret123").contains("secret123"));
    }

    @Test
    void testHash_NullPassword_ShouldThrowException() {
        assertThrows(IllegalArgumentException.class, () -> PasswordUtil.hash(null));
    }

    @Test
    void testVerify_CorrectPassword_ShouldReturnTrue() {
        assertTrue(PasswordUtil.verify("123456", PasswordUtil.hash("123456")));
    }

    @Test
    void testVerify_WrongPassword_ShouldReturnFalse() {
        assertFalse(PasswordUtil.verify("654321", PasswordUtil.hash("123456")));
    }

    @Test
    void testVerify_MalformedHash_ShouldReturnFalse() {
        assertFalse(PasswordUtil.verify("123456", "not-a-valid-hash"));
        assertFalse(PasswordUtil.verify("123456", "abc:###"));
        assertFalse(PasswordUtil.verify("123456", null));
        assertFalse(PasswordUtil.verify(null, PasswordUtil.hash("123456")));
    }
}
