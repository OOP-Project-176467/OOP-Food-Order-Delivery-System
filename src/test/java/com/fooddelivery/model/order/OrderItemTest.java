package com.fooddelivery.model.order;

import com.fooddelivery.model.restaurant.MenuItem;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class OrderItemTest {

    @Test
    void testGetItemName_MenuItemRenamedLater_ShouldKeepNameAtOrderTime() {
        MenuItem pho = new MenuItem("ITEM_1", "Pho bo", "Beef noodle soup", 45000);
        OrderItem orderItem = new OrderItem(pho, 2, 45000);

        pho.setName("Pho bo dac biet");
        pho.setPrice(60000);

        assertEquals("Pho bo", orderItem.getItemName());
        assertEquals(90000, orderItem.getSubtotal());
    }

    @Test
    void testConstructor_ExplicitSnapshotName_ShouldUseSnapshot() {
        MenuItem current = new MenuItem("ITEM_6", "Banh mi", "Bread", 20000);

        OrderItem orderItem = new OrderItem(current, 1, 5000, "Tra da");

        assertEquals("Tra da", orderItem.getItemName());
    }

    @Test
    void testConstructor_BlankSnapshotName_ShouldFallBackToMenuItemName() {
        MenuItem pho = new MenuItem("ITEM_1", "Pho bo", "Beef noodle soup", 45000);

        assertEquals("Pho bo", new OrderItem(pho, 1, 45000, " ").getItemName());
    }
}
