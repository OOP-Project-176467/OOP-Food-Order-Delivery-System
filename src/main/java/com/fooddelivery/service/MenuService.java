package com.fooddelivery.service;

import com.fooddelivery.exception.InvalidInputException;
import com.fooddelivery.exception.InvalidOperationException;
import com.fooddelivery.exception.ItemNotFoundException;
import com.fooddelivery.model.order.Order;
import com.fooddelivery.model.restaurant.MenuChangeRequest;
import com.fooddelivery.model.restaurant.MenuItem;
import com.fooddelivery.model.restaurant.Restaurant;
import com.fooddelivery.model.user.Manager;
import com.fooddelivery.model.user.RestaurantStaff;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

/**
 * Restaurant and menu operations: browsing/searching menus for customers,
 * direct menu management for managers, and menu change request workflows for staff/chefs.
 */
public class MenuService {
    public static final String REQUEST_FILTER_PENDING = "Pending";
    public static final String REQUEST_FILTER_APPROVED = "Approved";
    public static final String REQUEST_FILTER_REJECTED = "Rejected";
    public static final String REQUEST_FILTER_ALL = "All requests";

    public static final String REVIEW_FILTER_ALL = "All ratings";
    public static final String REVIEW_FILTER_5 = "5 ★";
    public static final String REVIEW_FILTER_4 = "4 ★";
    public static final String REVIEW_FILTER_3 = "3 ★";
    public static final String REVIEW_FILTER_2 = "2 ★";
    public static final String REVIEW_FILTER_1 = "1 ★";

    private final DataStore dataStore;

    public MenuService() {
        this(DataStore.getInstance());
    }

    public MenuService(DataStore dataStore) {
        if (dataStore == null) {
            throw new IllegalArgumentException("DataStore must not be null");
        }
        this.dataStore = dataStore;
    }

    /** Returns all restaurants managed by or assigned to this user (0..* for Manager, 0..1 for Staff/Chef). */
    public List<Restaurant> findRestaurantsOf(RestaurantStaff staff) {
        if (staff == null) {
            return List.of();
        }
        if (staff instanceof Manager manager) {
            return this.dataStore.findRestaurantsByManager(manager);
        }
        if (!staff.hasRestaurant()) {
            return List.of();
        }
        return this.dataStore.findRestaurantById(staff.getRestaurantId())
                .map(List::of)
                .orElse(List.of());
    }

    /** Returns the primary/first restaurant a staff member works at or manages, or {@code null} if none. */
    public Restaurant findRestaurantOf(RestaurantStaff staff) {
        List<Restaurant> owned = findRestaurantsOf(staff);
        return owned.isEmpty() ? null : owned.get(0);
    }

    /**
     * Creates a new restaurant owned exclusively by this Manager (1 restaurant has 1 Manager;
     * a Manager may create and manage multiple restaurants).
     */
    public Restaurant createRestaurant(RestaurantStaff actor, String name, String address)
            throws InvalidInputException, InvalidOperationException {
        if (actor == null) {
            throw new IllegalArgumentException("Manager must not be null");
        }
        if (!actor.canCreateRestaurant()) {
            throw new InvalidOperationException("Only restaurant managers can create a restaurant");
        }
        if (name == null || name.isBlank()) {
            throw new InvalidInputException("Restaurant name must not be empty");
        }
        if (address == null || address.isBlank()) {
            throw new InvalidInputException("Restaurant address must not be empty");
        }
        String trimmedName = name.trim();
        boolean duplicate = this.dataStore.getRestaurants().stream()
                .anyMatch(restaurant -> restaurant.getName().equalsIgnoreCase(trimmedName));
        if (duplicate) {
            throw new InvalidInputException("A restaurant named \"" + trimmedName + "\" already exists");
        }
        Restaurant restaurant = new Restaurant(
                this.dataStore.nextRestaurantId(),
                trimmedName,
                address.trim(),
                actor.getUserId()
        );
        this.dataStore.addRestaurant(restaurant);
        return restaurant;
    }

    public MenuItem addMenuItem(RestaurantStaff actor, Restaurant restaurant, String name, String description,
                                String priceText, boolean available)
            throws InvalidInputException, InvalidOperationException {
        requireMenuManager(actor, restaurant);
        return addMenuItem(restaurant, name, description, priceText, available);
    }

    public MenuItem updateMenuItem(RestaurantStaff actor, Restaurant restaurant, String itemId, String name,
                                   String description, String priceText, boolean available)
            throws InvalidInputException, ItemNotFoundException, InvalidOperationException {
        requireMenuManager(actor, restaurant);
        return updateMenuItem(restaurant, itemId, name, description, priceText, available);
    }

    public void removeMenuItem(RestaurantStaff actor, Restaurant restaurant, String itemId)
            throws ItemNotFoundException, InvalidOperationException {
        requireMenuManager(actor, restaurant);
        removeMenuItem(restaurant, itemId);
    }

    // ---------------------------------------------------------------- Menu change requests (Staff & Chef -> Manager)

    public MenuChangeRequest requestAddMenuItem(RestaurantStaff requester, Restaurant restaurant,
                                                String name, String description, String priceText,
                                                boolean available, String note)
            throws InvalidInputException, InvalidOperationException {
        this.dataStore.syncFromDatabase();
        Restaurant currentRestaurant = resolveRestaurant(restaurant);
        requireMenuRequester(requester, currentRestaurant);
        String validName = validateName(name);
        double price = parsePrice(priceText);
        MenuChangeRequest request = new MenuChangeRequest(
                currentRestaurant.getRestaurantId(),
                requester.getUserId(),
                requester.getUserName(),
                requester.getStaffRole(),
                MenuChangeRequest.ChangeType.ADD,
                null,
                validName,
                normalize(description),
                price,
                available,
                normalize(note)
        );
        this.dataStore.saveMenuChangeRequest(request);
        return request;
    }

    public MenuChangeRequest requestUpdateMenuItem(RestaurantStaff requester, Restaurant restaurant,
                                                   String itemId, String name, String description,
                                                   String priceText, boolean available, String note)
            throws InvalidInputException, ItemNotFoundException, InvalidOperationException {
        this.dataStore.syncFromDatabase();
        Restaurant currentRestaurant = resolveRestaurant(restaurant);
        requireMenuRequester(requester, currentRestaurant);
        MenuItem existing = currentRestaurant.getMenu().findItem(itemId);
        String validName = validateName(name);
        double price = parsePrice(priceText);
        MenuChangeRequest request = new MenuChangeRequest(
                currentRestaurant.getRestaurantId(),
                requester.getUserId(),
                requester.getUserName(),
                requester.getStaffRole(),
                MenuChangeRequest.ChangeType.UPDATE,
                existing.getItemId(),
                validName,
                normalize(description),
                price,
                available,
                normalize(note)
        );
        this.dataStore.saveMenuChangeRequest(request);
        return request;
    }

    public MenuChangeRequest requestDeleteMenuItem(RestaurantStaff requester, Restaurant restaurant,
                                                   String itemId, String note)
            throws ItemNotFoundException, InvalidOperationException {
        this.dataStore.syncFromDatabase();
        Restaurant currentRestaurant = resolveRestaurant(restaurant);
        requireMenuRequester(requester, currentRestaurant);
        MenuItem existing = currentRestaurant.getMenu().findItem(itemId);
        MenuChangeRequest request = new MenuChangeRequest(
                currentRestaurant.getRestaurantId(),
                requester.getUserId(),
                requester.getUserName(),
                requester.getStaffRole(),
                MenuChangeRequest.ChangeType.DELETE,
                existing.getItemId(),
                existing.getName(),
                existing.getDescription(),
                existing.getPrice(),
                existing.isAvailable(),
                normalize(note)
        );
        this.dataStore.saveMenuChangeRequest(request);
        return request;
    }

    public void approveMenuChangeRequest(RestaurantStaff manager, MenuChangeRequest request)
            throws InvalidOperationException, InvalidInputException, ItemNotFoundException {
        if (request == null) {
            throw new IllegalArgumentException("Menu change request must not be null");
        }
        this.dataStore.syncFromDatabase();
        MenuChangeRequest currentRequest = this.dataStore.findMenuChangeRequestById(request.getRequestId())
                .orElse(request);
        Restaurant restaurant = this.dataStore.findRestaurantById(currentRequest.getRestaurantId())
                .orElseThrow(() -> new InvalidOperationException("Restaurant for this request no longer exists"));
        requireMenuManager(manager, restaurant);
        if (!currentRequest.isPending()) {
            throw new InvalidOperationException("This menu change request has already been processed (" + currentRequest.getStatus() + ")");
        }

        switch (currentRequest.getChangeType()) {
            case ADD -> addMenuItem(restaurant, currentRequest.getItemName(), currentRequest.getItemDescription(),
                    String.valueOf(currentRequest.getItemPrice()), currentRequest.isItemAvailable());
            case UPDATE -> updateMenuItem(restaurant, currentRequest.getTargetItemId(), currentRequest.getItemName(),
                    currentRequest.getItemDescription(), String.valueOf(currentRequest.getItemPrice()), currentRequest.isItemAvailable());
            case DELETE -> removeMenuItem(restaurant, currentRequest.getTargetItemId());
        }

        currentRequest.approve(manager.getUserName());
        this.dataStore.updateMenuChangeRequest(currentRequest);
    }

    public void rejectMenuChangeRequest(RestaurantStaff manager, MenuChangeRequest request)
            throws InvalidOperationException {
        if (request == null) {
            throw new IllegalArgumentException("Menu change request must not be null");
        }
        this.dataStore.syncFromDatabase();
        MenuChangeRequest currentRequest = this.dataStore.findMenuChangeRequestById(request.getRequestId())
                .orElse(request);
        Restaurant restaurant = this.dataStore.findRestaurantById(currentRequest.getRestaurantId())
                .orElseThrow(() -> new InvalidOperationException("Restaurant for this request no longer exists"));
        requireMenuManager(manager, restaurant);
        if (!currentRequest.isPending()) {
            throw new InvalidOperationException("This menu change request has already been processed (" + currentRequest.getStatus() + ")");
        }
        currentRequest.reject(manager.getUserName());
        this.dataStore.updateMenuChangeRequest(currentRequest);
    }

    public List<MenuChangeRequest> getMenuChangeRequests(Restaurant restaurant, String statusFilter) {
        if (restaurant == null) {
            return List.of();
        }
        return this.dataStore.findMenuChangeRequestsByRestaurant(restaurant.getRestaurantId()).stream()
                .filter(request -> matchesRequestFilter(request, statusFilter))
                .sorted(Comparator.comparing(MenuChangeRequest::getCreatedAt).reversed())
                .collect(Collectors.toList());
    }

    public List<MenuChangeRequest> getMenuChangeRequestsByRequester(RestaurantStaff requester, String statusFilter) {
        if (requester == null || !requester.hasRestaurant()) {
            return List.of();
        }
        return this.dataStore.findMenuChangeRequestsByRestaurant(requester.getRestaurantId()).stream()
                .filter(request -> requester.getUserId().equals(request.getRequestedByUserId()))
                .filter(request -> matchesRequestFilter(request, statusFilter))
                .sorted(Comparator.comparing(MenuChangeRequest::getCreatedAt).reversed())
                .collect(Collectors.toList());
    }

    public long countPendingMenuChangeRequests(Restaurant restaurant) {
        if (restaurant == null) {
            return 0;
        }
        return this.dataStore.findMenuChangeRequestsByRestaurant(restaurant.getRestaurantId()).stream()
                .filter(MenuChangeRequest::isPending)
                .count();
    }

    public static boolean matchesRequestFilter(MenuChangeRequest request, String statusFilter) {
        if (request == null) {
            return false;
        }
        if (statusFilter == null || REQUEST_FILTER_ALL.equals(statusFilter)) {
            return true;
        }
        return switch (statusFilter) {
            case REQUEST_FILTER_PENDING -> request.getStatus() == MenuChangeRequest.Status.PENDING;
            case REQUEST_FILTER_APPROVED -> request.getStatus() == MenuChangeRequest.Status.APPROVED;
            case REQUEST_FILTER_REJECTED -> request.getStatus() == MenuChangeRequest.Status.REJECTED;
            default -> true;
        };
    }

    public MenuItem addMenuItem(Restaurant restaurant, String name, String description, String priceText,
                                boolean available) throws InvalidInputException {
        requireRestaurant(restaurant);
        this.dataStore.syncFromDatabase();
        Restaurant currentRestaurant = resolveRestaurant(restaurant);
        String validName = validateName(name);
        double price = parsePrice(priceText);
        MenuItem item = new MenuItem(this.dataStore.nextMenuItemId(), validName, normalize(description), price, available);
        currentRestaurant.getMenu().addItem(item);
        this.dataStore.persistMenuItem(currentRestaurant, item);
        return item;
    }

    public MenuItem updateMenuItem(Restaurant restaurant, String itemId, String name, String description,
                                   String priceText, boolean available)
            throws InvalidInputException, ItemNotFoundException {
        requireRestaurant(restaurant);
        this.dataStore.syncFromDatabase();
        Restaurant currentRestaurant = resolveRestaurant(restaurant);
        MenuItem item = currentRestaurant.getMenu().findItem(itemId);
        String validName = validateName(name);
        double price = parsePrice(priceText);
        item.setName(validName);
        item.setDescription(normalize(description));
        item.setPrice(price);
        item.setAvailable(available);
        this.dataStore.persistMenuItem(currentRestaurant, item);
        return item;
    }

    public void removeMenuItem(Restaurant restaurant, String itemId) throws ItemNotFoundException {
        requireRestaurant(restaurant);
        this.dataStore.syncFromDatabase();
        Restaurant currentRestaurant = resolveRestaurant(restaurant);
        currentRestaurant.getMenu().removeItem(itemId);
        this.dataStore.persistMenuItemDeletion(itemId);
    }

    private Restaurant resolveRestaurant(Restaurant restaurant) {
        return restaurant == null
                ? null
                : this.dataStore.findRestaurantById(restaurant.getRestaurantId()).orElse(restaurant);
    }

    public List<Restaurant> searchRestaurants(String keyword) {
        return filterRestaurants(this.dataStore.getRestaurants(), keyword);
    }

    public List<Order> getReviewedOrders(String restaurantId) {
        return this.dataStore.findReviewedOrdersByRestaurant(restaurantId);
    }

    public List<Order> getReviewedOrders(String restaurantId, String ratingFilter) {
        return getReviewedOrders(restaurantId).stream()
                .filter(order -> matchesRatingFilter(order, ratingFilter))
                .collect(Collectors.toList());
    }

    public static boolean matchesRatingFilter(Order order, String ratingFilter) {
        if (order == null || order.getReview() == null) {
            return false;
        }
        if (ratingFilter == null || REVIEW_FILTER_ALL.equals(ratingFilter)) {
            return true;
        }
        int rating = order.getReview().getRating();
        return switch (ratingFilter) {
            case REVIEW_FILTER_5 -> rating == 5;
            case REVIEW_FILTER_4 -> rating == 4;
            case REVIEW_FILTER_3 -> rating == 3;
            case REVIEW_FILTER_2 -> rating == 2;
            case REVIEW_FILTER_1 -> rating == 1;
            default -> true;
        };
    }

    public double calculateAverageRating(Restaurant restaurant, List<Order> reviewedOrders) {
        double fallback = restaurant == null ? 0.0 : restaurant.getRating();
        if (reviewedOrders == null || reviewedOrders.isEmpty()) {
            return fallback;
        }
        return reviewedOrders.stream()
                .filter(order -> order.getReview() != null)
                .mapToInt(order -> order.getReview().getRating())
                .average()
                .orElse(fallback);
    }

    public static List<Restaurant> filterRestaurants(List<Restaurant> restaurants, String keyword) {
        if (restaurants == null) {
            return List.of();
        }
        if (keyword == null || keyword.trim().isEmpty()) {
            return new ArrayList<>(restaurants);
        }
        String query = keyword.trim().toLowerCase(Locale.ROOT);
        List<Restaurant> matches = new ArrayList<>();
        for (Restaurant restaurant : restaurants) {
            if (containsIgnoreCase(restaurant.getName(), query)
                    || containsIgnoreCase(restaurant.getAddress(), query)
                    || hasMatchingMenuItem(restaurant, query)) {
                matches.add(restaurant);
            }
        }
        return matches;
    }

    public static List<MenuItem> filterMenuItems(List<MenuItem> items, String keyword) {
        if (items == null) {
            return List.of();
        }
        if (keyword == null || keyword.trim().isEmpty()) {
            return new ArrayList<>(items);
        }
        String query = keyword.trim().toLowerCase(Locale.ROOT);
        List<MenuItem> matches = new ArrayList<>();
        for (MenuItem item : items) {
            if (containsIgnoreCase(item.getName(), query) || containsIgnoreCase(item.getDescription(), query)) {
                matches.add(item);
            }
        }
        return matches;
    }

    private static boolean hasMatchingMenuItem(Restaurant restaurant, String query) {
        for (MenuItem item : restaurant.getMenu().getItems()) {
            if (containsIgnoreCase(item.getName(), query) || containsIgnoreCase(item.getDescription(), query)) {
                return true;
            }
        }
        return false;
    }

    private static boolean containsIgnoreCase(String value, String lowerQuery) {
        return value != null && value.toLowerCase(Locale.ROOT).contains(lowerQuery);
    }

    static String validateName(String name) throws InvalidInputException {
        if (name == null || name.isBlank()) {
            throw new InvalidInputException("Item name must not be empty");
        }
        return name.trim();
    }

    static double parsePrice(String priceText) throws InvalidInputException {
        if (priceText == null || priceText.isBlank()) {
            throw new InvalidInputException("Price must not be empty");
        }
        double price;
        try {
            price = Double.parseDouble(priceText.trim().replace(",", ""));
        } catch (NumberFormatException e) {
            throw new InvalidInputException("Price must be a number", e);
        }
        if (Double.isNaN(price) || Double.isInfinite(price)) {
            throw new InvalidInputException("Price must be a number");
        }
        if (price < 0) {
            throw new InvalidInputException("Price must not be negative");
        }
        return price;
    }

    private static String normalize(String text) {
        return text == null ? "" : text.trim();
    }

    private void requireMenuRequester(RestaurantStaff requester, Restaurant restaurant) throws InvalidOperationException {
        requireRestaurant(restaurant);
        if (requester == null || !requester.canRequestMenuChange()) {
            throw new InvalidOperationException("Only Staff and Chef can submit menu change requests");
        }
        if (!requester.belongsToRestaurant(restaurant)) {
            throw new InvalidOperationException("You can only submit menu requests for your own restaurant");
        }
    }

    private void requireMenuManager(RestaurantStaff actor, Restaurant restaurant) throws InvalidOperationException {
        requireRestaurant(restaurant);
        if (actor == null || !actor.canManageMenu()) {
            throw new InvalidOperationException("Only restaurant managers can modify the menu");
        }
        if (!actor.belongsToRestaurant(restaurant)) {
            throw new InvalidOperationException("You can only modify menus of restaurants you manage");
        }
    }

    private void requireRestaurant(Restaurant restaurant) {
        if (restaurant == null) {
            throw new IllegalArgumentException("Restaurant must not be null");
        }
    }
}
