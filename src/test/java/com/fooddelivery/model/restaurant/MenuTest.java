package com.fooddelivery.model.restaurant;

import com.fooddelivery.exception.ItemNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class MenuTest {
    private Menu menu;
    private MenuItem pho;

    @BeforeEach
    void setUp() {
        menu = new Menu("MENU_1");
        pho = new MenuItem("ITEM_1", "Pho", "Beef noodle soup", 45000);
    }

    @Test
    void testAddItem_NewItem_ShouldBeInMenu() throws ItemNotFoundException {
        menu.addItem(pho);

        assertEquals(1, menu.getItems().size());
        assertSame(pho, menu.findItem("ITEM_1"));
    }

    @Test
    void testAddItem_DuplicateId_ShouldThrowException() {
        menu.addItem(pho);
        MenuItem duplicate = new MenuItem("ITEM_1", "Bun cha", "Grilled pork", 40000);

        assertThrows(IllegalArgumentException.class, () -> menu.addItem(duplicate));
        assertEquals(1, menu.getItems().size());
    }

    @Test
    void testAddItem_Null_ShouldThrowException() {
        assertThrows(IllegalArgumentException.class, () -> menu.addItem(null));
    }

    @Test
    void testUpdateItem_ExistingItem_ShouldReplaceItem() throws ItemNotFoundException {
        menu.addItem(pho);
        MenuItem updated = new MenuItem("ITEM_1", "Pho dac biet", "Special beef noodle soup", 60000);

        menu.updateItem(updated);

        MenuItem found = menu.findItem("ITEM_1");
        assertEquals("Pho dac biet", found.getName());
        assertEquals(60000, found.getPrice());
        assertEquals(1, menu.getItems().size());
    }

    @Test
    void testUpdateItem_MissingItem_ShouldThrowItemNotFound() {
        assertThrows(ItemNotFoundException.class, () -> menu.updateItem(pho));
    }

    @Test
    void testRemoveItem_ExistingItem_ShouldRemoveFromMenu() throws ItemNotFoundException {
        menu.addItem(pho);

        menu.removeItem("ITEM_1");

        assertTrue(menu.getItems().isEmpty());
        assertThrows(ItemNotFoundException.class, () -> menu.findItem("ITEM_1"));
    }

    @Test
    void testRemoveItem_MissingItem_ShouldThrowItemNotFound() {
        menu.addItem(pho);

        assertThrows(ItemNotFoundException.class, () -> menu.removeItem("ITEM_99"));
        assertEquals(1, menu.getItems().size());
    }

    @Test
    void testFindItem_MissingItem_ShouldThrowItemNotFound() {
        assertThrows(ItemNotFoundException.class, () -> menu.findItem("ITEM_99"));
    }

    @Test
    void testGetItems_ModifyReturnedList_ShouldThrowException() {
        menu.addItem(pho);

        assertThrows(UnsupportedOperationException.class, () -> menu.getItems().clear());
    }
}
