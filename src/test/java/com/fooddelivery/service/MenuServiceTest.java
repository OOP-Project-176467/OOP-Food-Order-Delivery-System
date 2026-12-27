package com.fooddelivery.service;

import com.fooddelivery.exception.InvalidInputException;
import com.fooddelivery.exception.InvalidOperationException;
import com.fooddelivery.exception.ItemNotFoundException;
import com.fooddelivery.model.order.Cart;
import com.fooddelivery.model.order.Order;
import com.fooddelivery.model.order.OrderStatus;
import com.fooddelivery.model.restaurant.MenuChangeRequest;
import com.fooddelivery.model.restaurant.MenuItem;
import com.fooddelivery.model.restaurant.Restaurant;
import com.fooddelivery.model.user.Chef;
import com.fooddelivery.model.user.Customer;
import com.fooddelivery.model.user.Manager;
import com.fooddelivery.model.user.RestaurantStaff;
import com.fooddelivery.model.user.Staff;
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
    void testFindRestaurantsOf_SeededManager_ShouldManageBothSampleRestaurants() throws Exception {
        Manager manager = (Manager) dataStore.authenticate("manager", DataStore.DEFAULT_PASSWORD);

        List<Restaurant> managed = menuService.findRestaurantsOf(manager);
        assertEquals(2, managed.size());
        assertTrue(managed.contains(restaurant));
        assertTrue(managed.contains(dataStore.findRestaurantById("RES_2").orElseThrow()));
    }

    @Test
    void testCreateRestaurant_ManagerCanManageMultipleRestaurants_ShouldSetExclusiveOwner() throws Exception {
        Manager manager = (Manager) dataStore.authenticate("manager", DataStore.DEFAULT_PASSWORD);

        Restaurant created = menuService.createRestaurant(manager, " Com Tam ", " 5 Giai Phong ");

        assertEquals("RES_3", created.getRestaurantId());
        assertEquals("Com Tam", created.getName());
        assertEquals("5 Giai Phong", created.getAddress());
        assertEquals(manager.getUserId(), created.getManagerId());
        assertTrue(dataStore.getRestaurants().contains(created));
        assertEquals(3, menuService.findRestaurantsOf(manager).size());
    }

    @Test
    void testCreateRestaurant_InvalidOrNonManager_ShouldThrowAppropriateException() throws Exception {
        Manager manager = (Manager) dataStore.authenticate("manager", DataStore.DEFAULT_PASSWORD);
        Staff staff = new Staff("staff_x", "hash", "s@x.com", "0901000011");
        Chef chef = new Chef("chef_x", "hash", "c@x.com", "0901000012");

        assertThrows(InvalidInputException.class,
                () -> menuService.createRestaurant(manager, " ", "Address"));
        assertThrows(InvalidInputException.class,
                () -> menuService.createRestaurant(manager, "New Place", " "));
        assertThrows(InvalidInputException.class,
                () -> menuService.createRestaurant(manager, "pho ha noi", "Address"));
        assertThrows(InvalidOperationException.class,
                () -> menuService.createRestaurant(staff, "Staff Place", "Address"));
        assertThrows(InvalidOperationException.class,
                () -> menuService.createRestaurant(chef, "Chef Place", "Address"));
    }

    @Test
    void testMenuModification_ByStaffChefOrOtherManager_ShouldThrowInvalidOperation() throws Exception {
        Manager manager = (Manager) dataStore.authenticate("manager", DataStore.DEFAULT_PASSWORD);
        Manager otherManager = new Manager("other_mgr", "hash", "om@x.com", "0901000088");
        dataStore.registerUser(otherManager);
        StaffManagementService staffMgmt = new StaffManagementService(dataStore);
        Staff staff = staffMgmt.createStaffAccount(manager, restaurant, "", "");
        Chef chef = staffMgmt.createChefAccount(manager, restaurant, "", "");

        assertThrows(InvalidOperationException.class,
                () -> menuService.addMenuItem(staff, restaurant, "Bun", "", "30000", true));
        assertThrows(InvalidOperationException.class,
                () -> menuService.updateMenuItem(chef, restaurant, "ITEM_1", "Pho", "", "45000", true));
        assertThrows(InvalidOperationException.class,
                () -> menuService.removeMenuItem(staff, restaurant, "ITEM_1"));
        assertThrows(InvalidOperationException.class,
                () -> menuService.addMenuItem(otherManager, restaurant, "Hijack", "", "10000", true));

        MenuItem added = menuService.addMenuItem(manager, restaurant, "Pho tai", "Rare beef", "50000", true);
        assertEquals("Pho tai", added.getName());
    }

    @Test
    void testMenuChangeRequests_StaffAndChefSubmitAndManagerConfirmsOrRejects_ShouldApplyChanges() throws Exception {
        Manager manager = (Manager) dataStore.authenticate("manager", DataStore.DEFAULT_PASSWORD);
        StaffManagementService staffMgmt = new StaffManagementService(dataStore);
        Staff staff = staffMgmt.createStaffAccount(manager, restaurant, "", "");
        Chef chef = staffMgmt.createChefAccount(manager, restaurant, "", "");

        // Manager cannot submit a request (Manager edits menu directly).
        assertThrows(InvalidOperationException.class,
                () -> menuService.requestAddMenuItem(manager, restaurant, "Bun", "", "30000", true, ""));

        // Chef requests adding a new item; Staff requests updating ITEM_1 to sold out; Staff requests deleting ITEM_3.
        MenuChangeRequest addReq = menuService.requestAddMenuItem(
                chef, restaurant, "Pho tai lan", "Stir-fried rare beef pho", "55000", true, "Chef special");
        MenuChangeRequest updateReq = menuService.requestUpdateMenuItem(
                staff, restaurant, "ITEM_1", "Pho bo", "Beef noodle soup", "45000", false, "Sold out");
        MenuChangeRequest deleteReq = menuService.requestDeleteMenuItem(
                chef, restaurant, "ITEM_3", "Discontinued");

        // Menu is unchanged before Manager confirms.
        assertEquals(3, menuService.countPendingMenuChangeRequests(restaurant));
        assertTrue(restaurant.getMenu().findItem("ITEM_1").isAvailable());
        assertEquals(3, restaurant.getMenu().getItems().size());

        // Staff and Chef cannot approve or reject requests.
        assertThrows(InvalidOperationException.class, () -> menuService.approveMenuChangeRequest(staff, addReq));
        assertThrows(InvalidOperationException.class, () -> menuService.rejectMenuChangeRequest(chef, updateReq));

        // Manager confirms ADD and UPDATE with one click -> menu is updated immediately.
        menuService.approveMenuChangeRequest(manager, addReq);
        menuService.approveMenuChangeRequest(manager, updateReq);
        assertEquals(MenuChangeRequest.Status.APPROVED, addReq.getStatus());
        assertEquals("manager", addReq.getReviewedByUsername());
        assertEquals(4, restaurant.getMenu().getItems().size());
        assertTrue(restaurant.getMenu().getItems().stream().anyMatch(i -> i.getName().equals("Pho tai lan")));
        assertFalse(restaurant.getMenu().findItem("ITEM_1").isAvailable());

        // Manager rejects DELETE -> ITEM_3 stays on the menu.
        menuService.rejectMenuChangeRequest(manager, deleteReq);
        assertEquals(MenuChangeRequest.Status.REJECTED, deleteReq.getStatus());
        assertNotNull(restaurant.getMenu().findItem("ITEM_3"));
        assertEquals(0, menuService.countPendingMenuChangeRequests(restaurant));

        // Already processed request cannot be approved again.
        assertThrows(InvalidOperationException.class, () -> menuService.approveMenuChangeRequest(manager, addReq));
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
    void testGetReviewedOrders_WithRatingFilter_ShouldReturnOnlyMatchingStars() throws Exception {
        OrderService orderService = new OrderService(dataStore);
        Customer customer = (Customer) dataStore.authenticate("customer", DataStore.DEFAULT_PASSWORD);

        Cart cart1 = new Cart();
        cart1.addItem(restaurant.getMenu().findItem("ITEM_1"), 1);
        Order fiveStarOrder = orderService.placeOrder(customer, restaurant, cart1, null);
        orderService.updateOrderStatus(fiveStarOrder, OrderStatus.PREPARING);
        orderService.updateOrderStatus(fiveStarOrder, OrderStatus.COOKED);
        orderService.updateOrderStatus(fiveStarOrder, OrderStatus.WAITING_FOR_DRIVER);
        orderService.updateOrderStatus(fiveStarOrder, OrderStatus.DELIVERING);
        orderService.updateOrderStatus(fiveStarOrder, OrderStatus.DELIVERED);
        orderService.submitReview(fiveStarOrder, 5, "Delicious!");

        Cart cart2 = new Cart();
        cart2.addItem(restaurant.getMenu().findItem("ITEM_2"), 1);
        Order threeStarOrder = orderService.placeOrder(customer, restaurant, cart2, null);
        orderService.updateOrderStatus(threeStarOrder, OrderStatus.PREPARING);
        orderService.updateOrderStatus(threeStarOrder, OrderStatus.COOKED);
        orderService.updateOrderStatus(threeStarOrder, OrderStatus.WAITING_FOR_DRIVER);
        orderService.updateOrderStatus(threeStarOrder, OrderStatus.DELIVERING);
        orderService.updateOrderStatus(threeStarOrder, OrderStatus.DELIVERED);
        orderService.submitReview(threeStarOrder, 3, "Average");

        assertEquals(2, menuService.getReviewedOrders("RES_1", MenuService.REVIEW_FILTER_ALL).size());
        assertEquals(1, menuService.getReviewedOrders("RES_1", MenuService.REVIEW_FILTER_5).size());
        assertEquals(fiveStarOrder.getOrderId(),
                menuService.getReviewedOrders("RES_1", MenuService.REVIEW_FILTER_5).get(0).getOrderId());
        assertEquals(1, menuService.getReviewedOrders("RES_1", MenuService.REVIEW_FILTER_3).size());
        assertEquals(threeStarOrder.getOrderId(),
                menuService.getReviewedOrders("RES_1", MenuService.REVIEW_FILTER_3).get(0).getOrderId());
        assertTrue(menuService.getReviewedOrders("RES_1", MenuService.REVIEW_FILTER_1).isEmpty());
    }
}
