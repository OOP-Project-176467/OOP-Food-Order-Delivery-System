package com.fooddelivery.controller;

import com.fooddelivery.exception.InvalidQuantityException;
import com.fooddelivery.exception.ItemNotFoundException;
import com.fooddelivery.model.order.Cart;
import com.fooddelivery.model.restaurant.MenuItem;
import com.fooddelivery.model.restaurant.Restaurant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CustomerMainControllerTest {
    private Restaurant phoRestaurant;
    private Restaurant bunRestaurant;
    private List<Restaurant> restaurants;
    private Cart cart;

    @BeforeEach
    void setUp() {
        phoRestaurant = new Restaurant("RES_1", "Pho Ha Noi", "12 Ta Quang Buu");
        phoRestaurant.getMenu().addItem(new MenuItem("ITEM_1", "Pho bo", "Beef noodle soup", 45000));
        phoRestaurant.getMenu().addItem(new MenuItem("ITEM_2", "Quay", "Crispy fried dough", 5000, false));

        bunRestaurant = new Restaurant("RES_2", "Bun Cha Huong Lien", "24 Le Van Huu");
        bunRestaurant.getMenu().addItem(new MenuItem("ITEM_3", "Bun cha", "Grilled pork noodles", 50000));

        restaurants = List.of(phoRestaurant, bunRestaurant);
        cart = new Cart();
    }

    @Test
    void testFilterRestaurants_BlankKeyword_ShouldReturnAllRestaurants() {
        List<Restaurant> result = CustomerMainController.filterRestaurants(restaurants, "   ");

        assertEquals(2, result.size());
    }

    @Test
    void testFilterRestaurants_ByNameOrAddress_ShouldReturnMatchingRestaurants() {
        List<Restaurant> byName = CustomerMainController.filterRestaurants(restaurants, "huong lien");
        List<Restaurant> byAddress = CustomerMainController.filterRestaurants(restaurants, "ta quang buu");

        assertEquals(1, byName.size());
        assertEquals("RES_2", byName.get(0).getRestaurantId());
        assertEquals(1, byAddress.size());
        assertEquals("RES_1", byAddress.get(0).getRestaurantId());
    }

    @Test
    void testFilterRestaurants_ByMenuDishName_ShouldReturnMatchingRestaurant() {
        List<Restaurant> result = CustomerMainController.filterRestaurants(restaurants, "beef noodle");

        assertEquals(1, result.size());
        assertEquals("RES_1", result.get(0).getRestaurantId());
    }

    @Test
    void testFilterRestaurants_NoMatch_ShouldReturnEmptyList() {
        List<Restaurant> result = CustomerMainController.filterRestaurants(restaurants, "pizza");

        assertTrue(result.isEmpty());
    }

    @Test
    void testFilterMenuItems_ByKeyword_ShouldReturnMatchingDishes() {
        List<MenuItem> result = CustomerMainController.filterMenuItems(phoRestaurant.getMenu().getItems(), "pho");

        assertEquals(1, result.size());
        assertEquals("ITEM_1", result.get(0).getItemId());
    }

    @Test
    void testParseQuantity_ValidInteger_ShouldReturnParsedValue() throws Exception {
        assertEquals(3, CustomerMainController.parseQuantity(" 3 "));
        assertEquals(-2, CustomerMainController.parseQuantity("-2"));
    }

    @Test
    void testParseQuantity_BlankOrNonNumeric_ShouldThrowInvalidQuantity() {
        assertThrows(InvalidQuantityException.class, () -> CustomerMainController.parseQuantity("  "));
        assertThrows(InvalidQuantityException.class, () -> CustomerMainController.parseQuantity("abc"));
    }

    @Test
    void testAddItemToCart_ValidItem_ShouldUpdateCartAndQuantity() throws Exception {
        MenuItem pho = phoRestaurant.getMenu().findItem("ITEM_1");

        CustomerMainController.addItemToCart(phoRestaurant, cart, pho, "2");

        assertEquals(1, cart.getItems().size());
        assertEquals(2, CustomerMainController.getTotalCartQuantity(cart));
        assertEquals(90000, cart.calculateTotal());
    }

    @Test
    void testAddItemToCart_ZeroOrNegativeQuantity_ShouldThrowInvalidQuantity() throws Exception {
        MenuItem pho = phoRestaurant.getMenu().findItem("ITEM_1");

        assertThrows(InvalidQuantityException.class,
                () -> CustomerMainController.addItemToCart(phoRestaurant, cart, pho, "0"));
        assertThrows(InvalidQuantityException.class,
                () -> CustomerMainController.addItemToCart(phoRestaurant, cart, pho, "-1"));
        assertTrue(cart.isEmpty());
    }

    @Test
    void testAddItemToCart_UnavailableItem_ShouldThrowItemNotFound() throws Exception {
        MenuItem quay = phoRestaurant.getMenu().findItem("ITEM_2");

        assertThrows(ItemNotFoundException.class,
                () -> CustomerMainController.addItemToCart(phoRestaurant, cart, quay, "1"));
        assertTrue(cart.isEmpty());
    }

    @Test
    void testAddItemToCart_ItemFromDifferentRestaurant_ShouldThrowItemNotFound() throws Exception {
        MenuItem bunCha = bunRestaurant.getMenu().findItem("ITEM_3");

        assertThrows(ItemNotFoundException.class,
                () -> CustomerMainController.addItemToCart(phoRestaurant, cart, bunCha, "1"));
        assertTrue(cart.isEmpty());
    }

    @Test
    void testFormatCurrency_ShouldFormatWithThousandSeparators() {
        assertEquals("45,000 VND", CustomerMainController.formatCurrency(45000));
    }

    @Test
    void testFormatStarRating_ValidRatings_ShouldRenderStarsAndScore() {
        assertEquals("★★★★★ (5/5)", CustomerMainController.formatStarRating(5));
        assertEquals("★★★☆☆ (3/5)", CustomerMainController.formatStarRating(3));
        assertEquals("☆☆☆☆☆ (0/5)", CustomerMainController.formatStarRating(-1));
    }

    @Test
    void testFindRestaurantsInCart_ItemsFromMultipleStores_ShouldReturnDistinctRestaurantsInOrder() throws Exception {
        cart.addItem(phoRestaurant.getMenu().findItem("ITEM_1"), 1);
        cart.addItem(bunRestaurant.getMenu().findItem("ITEM_3"), 2);

        List<Restaurant> stores = CustomerMainController.findRestaurantsInCart(cart, restaurants);

        assertEquals(2, stores.size());
        assertEquals("RES_1", stores.get(0).getRestaurantId());
        assertEquals("RES_2", stores.get(1).getRestaurantId());
    }
}
