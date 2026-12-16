package com.fooddelivery.model.order;

import com.fooddelivery.exception.InvalidQuantityException;
import com.fooddelivery.exception.ItemNotFoundException;
import com.fooddelivery.model.restaurant.MenuItem;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CartTest {
    private Cart cart;
    private MenuItem pho;
    private MenuItem tea;

    @BeforeEach
    void setUp() {
        cart = new Cart();
        pho = new MenuItem("ITEM_1", "Pho bo", "Beef noodle soup", 45000);
        tea = new MenuItem("ITEM_2", "Tra da", "Iced tea", 5000);
    }

    @Test
    void testAddItem_NewItems_ShouldCalculateTotal() throws InvalidQuantityException {
        cart.addItem(pho, 2);
        cart.addItem(tea, 1);

        assertEquals(2, cart.getItems().size());
        assertEquals(95000, cart.calculateTotal());
    }

    @Test
    void testAddItem_SameItemTwice_ShouldMergeQuantity() throws InvalidQuantityException {
        cart.addItem(pho, 1);
        cart.addItem(pho, 2);

        assertEquals(1, cart.getItems().size());
        assertEquals(3, cart.getItems().get(0).getQuantity());
    }

    @Test
    void testAddItem_ZeroQuantity_ShouldThrowInvalidQuantity() {
        assertThrows(InvalidQuantityException.class, () -> cart.addItem(pho, 0));
        assertTrue(cart.isEmpty());
    }

    @Test
    void testUpdateQuantity_ExistingItem_ShouldChangeTotal() throws Exception {
        cart.addItem(pho, 1);

        cart.updateQuantity("ITEM_1", 3);

        assertEquals(135000, cart.calculateTotal());
    }

    @Test
    void testUpdateQuantity_NegativeQuantity_ShouldThrowInvalidQuantity() throws InvalidQuantityException {
        cart.addItem(pho, 1);

        assertThrows(InvalidQuantityException.class, () -> cart.updateQuantity("ITEM_1", -1));
        assertEquals(1, cart.getItems().get(0).getQuantity());
    }

    @Test
    void testRemoveItem_MissingItem_ShouldThrowItemNotFound() {
        assertThrows(ItemNotFoundException.class, () -> cart.removeItem("ITEM_99"));
    }

    @Test
    void testRemoveItem_ExistingItem_ShouldEmptyCart() throws Exception {
        cart.addItem(pho, 1);

        cart.removeItem("ITEM_1");

        assertTrue(cart.isEmpty());
        assertEquals(0, cart.calculateTotal());
    }
}
