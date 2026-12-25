package com.fooddelivery.service;

import com.fooddelivery.exception.InvalidInputException;
import com.fooddelivery.exception.InvalidOperationException;
import com.fooddelivery.exception.ItemNotFoundException;
import com.fooddelivery.model.restaurant.MenuItem;
import com.fooddelivery.model.restaurant.Restaurant;
import com.fooddelivery.model.user.RestaurantStaff;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class MenuServiceTest {
    private DataStore dataStore;
    private MenuService menuService;
    private Restaurant restaurant;

    @BeforeEach
    void setUp() {
        dataStore = new DataStore();
        menuService = new MenuService(dataStore);
        restaurant = dataStore.findRestaurantById("RES_1").orElseThrow();
    }

    @Test
    void testFindRestaurantOf_SeededStaff_ShouldReturnAssignedRestaurant() throws Exception {
        RestaurantStaff staff = (RestaurantStaff) dataStore.authenticate("staff", DataStore.DEFAULT_PASSWORD);

        assertSame(restaurant, menuService.findRestaurantOf(staff));
    }

    @Test
    void testAssignRestaurant_UnassignedStaff_ShouldLinkRestaurant() throws Exception {
        RestaurantStaff staff = new RestaurantStaff("chef", "hash", "chef@x.com", "0901000010", "Chef");

        menuService.assignRestaurant(staff, restaurant);

        assertSame(restaurant, menuService.findRestaurantOf(staff));
    }

    @Test
    void testAssignRestaurant_AlreadyAssigned_ShouldThrowInvalidOperation() throws Exception {
        RestaurantStaff staff = (RestaurantStaff) dataStore.authenticate("staff", DataStore.DEFAULT_PASSWORD);
        Restaurant other = dataStore.findRestaurantById("RES_2").orElseThrow();

        assertThrows(InvalidOperationException.class, () -> menuService.assignRestaurant(staff, other));
    }

    @Test
    void testAddMenuItem_ValidInput_ShouldBeFindableWithNewId() throws Exception {
        MenuItem item = menuService.addMenuItem(restaurant, "  Pho tron ", "Dry pho", "55000", true);

        assertEquals("ITEM_7", item.getItemId());
        assertEquals("Pho tron", item.getName());
        assertSame(item, restaurant.getMenu().findItem("ITEM_7"));
    }

    @Test
    void testAddMenuItem_BlankName_ShouldThrowInvalidInput() {
        int before = restaurant.getMenu().getItems().size();

        assertThrows(InvalidInputException.class, () -> menuService.addMenuItem(restaurant, "  ", "", "1000", true));
        assertEquals(before, restaurant.getMenu().getItems().size());
    }

    @Test
    void testAddMenuItem_NegativePrice_ShouldThrowInvalidInput() {
        assertThrows(InvalidInputException.class, () -> menuService.addMenuItem(restaurant, "Tea", "", "-1", true));
    }

    @Test
    void testAddMenuItem_NonNumericPrice_ShouldThrowInvalidInput() {
        assertThrows(InvalidInputException.class, () -> menuService.addMenuItem(restaurant, "Tea", "", "abc", true));
    }

    @Test
    void testParsePrice_WithThousandsSeparator_ShouldParse() throws Exception {
        assertEquals(45000, MenuService.parsePrice("45,000"));
    }

    @Test
    void testUpdateMenuItem_ExistingItem_ShouldChangeSameInstance() throws Exception {
        MenuItem pho = restaurant.getMenu().findItem("ITEM_1");

        menuService.updateMenuItem(restaurant, "ITEM_1", "Pho bo tai", "Rare beef", "50000", false);

        assertEquals("Pho bo tai", pho.getName());
        assertEquals(50000, pho.getPrice());
        assertFalse(pho.isAvailable());
        assertSame(pho, dataStore.findRestaurantById("RES_1").orElseThrow().getMenu().findItem("ITEM_1"));
    }

    @Test
    void testUpdateMenuItem_InvalidPrice_ShouldKeepOldValues() throws Exception {
        MenuItem pho = restaurant.getMenu().findItem("ITEM_1");

        assertThrows(InvalidInputException.class,
                () -> menuService.updateMenuItem(restaurant, "ITEM_1", "New name", "", "-5", true));
        assertEquals("Pho bo", pho.getName());
        assertEquals(45000, pho.getPrice());
    }

    @Test
    void testRemoveMenuItem_MissingItem_ShouldThrowItemNotFound() throws Exception {
        menuService.removeMenuItem(restaurant, "ITEM_1");

        assertThrows(ItemNotFoundException.class, () -> restaurant.getMenu().findItem("ITEM_1"));
        assertThrows(ItemNotFoundException.class, () -> menuService.removeMenuItem(restaurant, "ITEM_1"));
    }

    @Test
    void testFilterRestaurants_BlankKeyword_ShouldReturnAllRestaurants() {
        List<Restaurant> result = menuService.searchRestaurants("   ");

        assertEquals(2, result.size());
    }

    @Test
    void testFilterRestaurants_ByNameAddressOrDish_ShouldReturnMatchingRestaurants() {
        List<Restaurant> byName = menuService.searchRestaurants("huong lien");
        List<Restaurant> byAddress = menuService.searchRestaurants("ta quang buu");
        List<Restaurant> byDish = menuService.searchRestaurants("beef noodle");
        List<Restaurant> noMatch = menuService.searchRestaurants("pizza");

        assertEquals(1, byName.size());
        assertEquals("RES_2", byName.get(0).getRestaurantId());
        assertEquals(1, byAddress.size());
        assertEquals("RES_1", byAddress.get(0).getRestaurantId());
        assertEquals(1, byDish.size());
        assertEquals("RES_1", byDish.get(0).getRestaurantId());
        assertTrue(noMatch.isEmpty());
    }

    @Test
    void testFilterMenuItems_ByKeyword_ShouldReturnMatchingDishes() {
        List<MenuItem> result = MenuService.filterMenuItems(restaurant.getMenu().getItems(), "pho bo");

        assertEquals(1, result.size());
        assertEquals("ITEM_1", result.get(0).getItemId());
    }

    @Test
    void testParsePrice_VietnameseThousandsSeparator_ShouldParse() throws Exception {
        assertEquals(45000, MenuService.parsePrice("45.000"));
        assertEquals(1250000, MenuService.parsePrice(" 1.250.000 "));
        assertEquals(1250000, MenuService.parsePrice("1,250,000"));
    }

    @Test
    void testParsePrice_DecimalPart_ShouldParse() throws Exception {
        assertEquals(45000.5, MenuService.parsePrice("45000.5"));
        assertEquals(45000.5, MenuService.parsePrice("45000,5"));
        assertEquals(45000.5, MenuService.parsePrice("45.000,5"));
        assertEquals(45000.5, MenuService.parsePrice("45,000.5"));
    }

    @Test
    void testParsePrice_AmbiguousFormat_ShouldThrowInvalidInput() {
        for (String text : new String[]{"45.00.000", "1.250,000", "45000.000", "5e3", "45000d", "."}) {
            assertThrows(InvalidInputException.class, () -> MenuService.parsePrice(text), text);
        }
    }
}
