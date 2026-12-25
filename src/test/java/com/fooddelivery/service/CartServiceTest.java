package com.fooddelivery.service;

import com.fooddelivery.exception.EmptyCartException;
import com.fooddelivery.exception.InvalidQuantityException;
import com.fooddelivery.exception.ItemNotFoundException;
import com.fooddelivery.model.order.Cart;
import com.fooddelivery.model.restaurant.MenuItem;
import com.fooddelivery.model.restaurant.Restaurant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CartServiceTest {
    private DataStore dataStore;
    private CartService cartService;
    private Restaurant phoRestaurant;
    private Restaurant bunRestaurant;
    private Cart cart;

    @BeforeEach
    void setUp() {
        dataStore = new DataStore();
        cartService = new CartService(dataStore);
        phoRestaurant = dataStore.findRestaurantById("RES_1").orElseThrow();
        bunRestaurant = dataStore.findRestaurantById("RES_2").orElseThrow();
        cart = new Cart();
    }

    @Test
    void testParseQuantity_ValidInteger_ShouldReturnParsedValue() throws Exception {
        assertEquals(3, CartService.parseQuantity(" 3 "));
        assertEquals(-2, CartService.parseQuantity("-2"));
    }

    @Test
    void testParseQuantity_BlankOrNonNumeric_ShouldThrowInvalidQuantity() {
        assertThrows(InvalidQuantityException.class, () -> CartService.parseQuantity("  "));
        assertThrows(InvalidQuantityException.class, () -> CartService.parseQuantity("abc"));
    }

    @Test
    void testAddItemToCart_ValidItem_ShouldUpdateCartAndQuantity() throws Exception {
        MenuItem pho = phoRestaurant.getMenu().findItem("ITEM_1");

        int added = cartService.addItemToCart(phoRestaurant, cart, pho, "2");

        assertEquals(2, added);
        assertEquals(1, cart.getItems().size());
        assertEquals(2, CartService.getTotalQuantity(cart));
        assertEquals(90000, cart.calculateTotal());
    }

    @Test
    void testAddItemToCart_ZeroOrNegativeQuantity_ShouldThrowInvalidQuantity() throws Exception {
        MenuItem pho = phoRestaurant.getMenu().findItem("ITEM_1");

        assertThrows(InvalidQuantityException.class,
                () -> cartService.addItemToCart(phoRestaurant, cart, pho, "0"));
        assertThrows(InvalidQuantityException.class,
                () -> cartService.addItemToCart(phoRestaurant, cart, pho, "-1"));
        assertTrue(cart.isEmpty());
    }

    @Test
    void testAddItemToCart_UnavailableItem_ShouldThrowItemNotFound() throws Exception {
        MenuItem quay = phoRestaurant.getMenu().findItem("ITEM_3");
        quay.setAvailable(false);

        assertThrows(ItemNotFoundException.class,
                () -> cartService.addItemToCart(phoRestaurant, cart, quay, "1"));
        assertTrue(cart.isEmpty());
    }

    @Test
    void testAddItemToCart_ItemFromDifferentRestaurant_ShouldThrowItemNotFound() throws Exception {
        MenuItem bunCha = bunRestaurant.getMenu().findItem("ITEM_4");

        assertThrows(ItemNotFoundException.class,
                () -> cartService.addItemToCart(phoRestaurant, cart, bunCha, "1"));
        assertTrue(cart.isEmpty());
    }

    @Test
    void testUpdateRemoveAndClearCart_ValidOperations_ShouldModifyCart() throws Exception {
        MenuItem pho = phoRestaurant.getMenu().findItem("ITEM_1");
        cartService.addItemToCart(phoRestaurant, cart, pho, "1");

        cartService.updateItemQuantity(cart, "ITEM_1", "4");
        assertEquals(4, CartService.getTotalQuantity(cart));

        cartService.removeItem(cart, "ITEM_1");
        assertTrue(cart.isEmpty());

        assertThrows(EmptyCartException.class, () -> cartService.clearCart(cart));
    }

    @Test
    void testFindRestaurantsInCart_ItemsFromMultipleStores_ShouldReturnDistinctRestaurantsInOrder() throws Exception {
        cart.addItem(phoRestaurant.getMenu().findItem("ITEM_1"), 1);
        cart.addItem(bunRestaurant.getMenu().findItem("ITEM_4"), 2);

        List<Restaurant> stores = cartService.findRestaurantsInCart(cart);

        assertEquals(2, stores.size());
        assertEquals("RES_1", stores.get(0).getRestaurantId());
        assertEquals("RES_2", stores.get(1).getRestaurantId());
    }

    @Test
    void testGroupItemsByRestaurant_MultipleStores_ShouldGroupItemsByOwner() throws Exception {
        cart.addItem(phoRestaurant.getMenu().findItem("ITEM_1"), 2);
        cart.addItem(phoRestaurant.getMenu().findItem("ITEM_3"), 1);
        cart.addItem(bunRestaurant.getMenu().findItem("ITEM_4"), 1);

        var grouped = cartService.groupItemsByRestaurant(cart);

        assertEquals(2, grouped.size());
        assertEquals(2, grouped.get(phoRestaurant).size());
        assertEquals(1, grouped.get(bunRestaurant).size());
    }

    @Test
    void testResolveCartRestaurant_NullSessionRestaurant_ShouldFindOwnerFromDataStore() throws Exception {
        cart.addItem(phoRestaurant.getMenu().findItem("ITEM_1"), 1);

        Restaurant resolved = cartService.resolveCartRestaurant(cart, null);

        assertNotNull(resolved);
        assertEquals("RES_1", resolved.getRestaurantId());
    }
}
