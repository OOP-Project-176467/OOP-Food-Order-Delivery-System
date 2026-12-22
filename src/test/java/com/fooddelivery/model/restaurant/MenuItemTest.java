package com.fooddelivery.model.restaurant;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class MenuItemTest {

    @Test
    void testConstructor_ValidPrice_ShouldStoreFields() {
        MenuItem item = new MenuItem("ITEM_1", "Pho", "Beef noodle soup", 45000);

        assertEquals("ITEM_1", item.getItemId());
        assertEquals("Pho", item.getName());
        assertEquals("Beef noodle soup", item.getDescription());
        assertEquals(45000, item.getPrice());
        assertTrue(item.isAvailable());
    }

    @Test
    void testConstructor_ZeroPrice_ShouldBeAllowed() {
        MenuItem item = new MenuItem("ITEM_1", "Water", "Free water", 0);

        assertEquals(0, item.getPrice());
    }

    @Test
    void testConstructor_NegativePrice_ShouldThrowException() {
        assertThrows(IllegalArgumentException.class,
                () -> new MenuItem("ITEM_1", "Pho", "Beef noodle soup", -1));
    }

    @Test
    void testSetPrice_NegativePrice_ShouldThrowAndKeepOldPrice() {
        MenuItem item = new MenuItem("ITEM_1", "Pho", "Beef noodle soup", 45000);

        assertThrows(IllegalArgumentException.class, () -> item.setPrice(-5000));
        assertEquals(45000, item.getPrice());
    }

    @Test
    void testSetAvailable_False_ShouldMarkUnavailable() {
        MenuItem item = new MenuItem("ITEM_1", "Pho", "Beef noodle soup", 45000);

        item.setAvailable(false);

        assertFalse(item.isAvailable());
    }
}
