package com.fooddelivery.model.restaurant;

import com.fooddelivery.exception.ItemNotFoundException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class RestaurantTest {

    @Test
    void testConstructor_ValidData_ShouldStoreFields() {
        Restaurant restaurant = new Restaurant("RES_1", "Pho 24", "1 Dai Co Viet");

        assertEquals("RES_1", restaurant.getRestaurantId());
        assertEquals("Pho 24", restaurant.getName());
        assertEquals("1 Dai Co Viet", restaurant.getAddress());
        assertEquals(0f, restaurant.getRating());
    }

    @Test
    void testGetMenu_NewRestaurant_ShouldHaveOwnEmptyMenu() {
        Restaurant restaurant = new Restaurant("RES_1", "Pho 24", "1 Dai Co Viet");

        assertNotNull(restaurant.getMenu());
        assertEquals("MENU_RES_1", restaurant.getMenu().getMenuId());
        assertTrue(restaurant.getMenu().getItems().isEmpty());
    }

    @Test
    void testGetMenu_DifferentRestaurants_ShouldNotShareMenu() {
        Restaurant first = new Restaurant("RES_1", "Pho 24", "1 Dai Co Viet");
        Restaurant second = new Restaurant("RES_2", "Bun Cha", "2 Ta Quang Buu");

        first.getMenu().addItem(new MenuItem("ITEM_1", "Pho", "Beef noodle soup", 45000));

        assertNotSame(first.getMenu(), second.getMenu());
        assertTrue(second.getMenu().getItems().isEmpty());
    }

    @Test
    void testGetMenu_AddItemThroughRestaurant_ShouldBeFindable() throws ItemNotFoundException {
        Restaurant restaurant = new Restaurant("RES_1", "Pho 24", "1 Dai Co Viet");
        MenuItem pho = new MenuItem("ITEM_1", "Pho", "Beef noodle soup", 45000);

        restaurant.getMenu().addItem(pho);

        assertSame(pho, restaurant.getMenu().findItem("ITEM_1"));
    }
}
