package com.fooddelivery.service;

import com.fooddelivery.database.DatabaseManager;
import com.fooddelivery.database.SqliteRepository;
import com.fooddelivery.exception.AuthenticationException;
import com.fooddelivery.exception.ItemNotFoundException;
import com.fooddelivery.exception.UserAlreadyExistsException;
import com.fooddelivery.model.order.Order;
import com.fooddelivery.model.order.OrderStatus;
import com.fooddelivery.model.payment.Voucher;
import com.fooddelivery.model.restaurant.Menu;
import com.fooddelivery.model.restaurant.MenuChangeRequest;
import com.fooddelivery.model.restaurant.MenuItem;
import com.fooddelivery.model.restaurant.Restaurant;
import com.fooddelivery.model.user.Admin;
import com.fooddelivery.model.user.Customer;
import com.fooddelivery.model.user.Driver;
import com.fooddelivery.model.user.Manager;
import com.fooddelivery.model.user.RestaurantStaff;
import com.fooddelivery.model.user.User;
import com.fooddelivery.util.PasswordUtil;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;

public class DataStore {
    public static final String DEFAULT_PASSWORD = "123456";

    private static DataStore instance;

    private final DatabaseManager databaseManager;
    private final SqliteRepository repository;

    private final List<User> users = new ArrayList<>();
    private final List<Restaurant> restaurants = new ArrayList<>();
    private final List<Order> orders = new ArrayList<>();
    private final List<Voucher> vouchers = new ArrayList<>();
    private final List<MenuChangeRequest> menuChangeRequests = new ArrayList<>();

    DataStore() {
        this(DatabaseManager.inMemory());
    }

    public DataStore(DatabaseManager databaseManager) {
        if (databaseManager == null) {
            throw new IllegalArgumentException("DatabaseManager must not be null");
        }
        this.databaseManager = databaseManager;
        this.repository = new SqliteRepository(databaseManager);
        this.databaseManager.initializeSchema();
        if (this.repository.isEmpty()) {
            seedMockData();
        }
        reloadFromDatabase();
    }

    public static synchronized DataStore getInstance() {
        if (instance == null) {
            instance = new DataStore(DatabaseManager.fromConfig());
        }
        return instance;
    }

    public DatabaseManager getDatabaseManager() {
        return this.databaseManager;
    }

    public List<User> getUsers() { return Collections.unmodifiableList(this.users); }
    public List<Restaurant> getRestaurants() { return Collections.unmodifiableList(this.restaurants); }
    public List<Order> getOrders() { return Collections.unmodifiableList(this.orders); }
    public List<Voucher> getVouchers() { return Collections.unmodifiableList(this.vouchers); }
    public List<MenuChangeRequest> getMenuChangeRequests() { return Collections.unmodifiableList(this.menuChangeRequests); }

    public synchronized void reloadFromDatabase() {
        List<User> loadedUsers = this.repository.loadUsers();
        List<Restaurant> loadedRestaurants = this.repository.loadRestaurants();
        List<Voucher> loadedVouchers = this.repository.loadVouchers();
        List<Order> loadedOrders = this.repository.loadOrders(loadedUsers, loadedRestaurants, loadedVouchers);
        List<MenuChangeRequest> loadedRequests = this.repository.loadMenuChangeRequests();

        this.users.clear();
        this.users.addAll(loadedUsers);
        this.restaurants.clear();
        this.restaurants.addAll(loadedRestaurants);
        this.vouchers.clear();
        this.vouchers.addAll(loadedVouchers);
        this.orders.clear();
        this.orders.addAll(loadedOrders);
        this.menuChangeRequests.clear();
        this.menuChangeRequests.addAll(loadedRequests);
    }

    public Optional<User> findUserByUsername(String username) {
        if (username == null) {
            return Optional.empty();
        }
        String key = username.trim();
        return this.users.stream()
                .filter(user -> user.getUserName().equalsIgnoreCase(key))
                .findFirst();
    }

    public Optional<User> findUserById(String userId) {
        if (userId == null || userId.isBlank()) {
            return Optional.empty();
        }
        String key = userId.trim();
        return this.users.stream()
                .filter(user -> user.getUserId().equals(key))
                .findFirst();
    }

    public User authenticate(String username, String password) throws AuthenticationException {
        User user = findUserByUsername(username).orElseThrow(AuthenticationException::new);
        if (!PasswordUtil.verify(password, user.getPasswordHash())) {
            throw new AuthenticationException();
        }
        if (user.isLocked()) {
            throw new AuthenticationException("This account has been locked. Please contact the administrator.");
        }
        return user;
    }

    public void registerUser(User user) throws UserAlreadyExistsException {
        if (user == null) {
            throw new IllegalArgumentException("User must not be null");
        }
        if (findUserByUsername(user.getUserName()).isPresent()) {
            throw new UserAlreadyExistsException("Username \"" + user.getUserName() + "\" is already taken!");
        }
        this.repository.insertUser(user);
        this.users.add(user);
    }

    public void updateUser(User user) {
        if (user == null) {
            throw new IllegalArgumentException("User must not be null");
        }
        this.repository.updateUser(user);
    }

    public void saveRestaurant(Restaurant restaurant) {
        if (restaurant == null) {
            throw new IllegalArgumentException("Restaurant must not be null");
        }
        this.repository.saveRestaurant(restaurant);
        if (findRestaurantById(restaurant.getRestaurantId()).isEmpty()) {
            this.restaurants.add(restaurant);
        }
    }

    public void saveMenuItem(String restaurantId, MenuItem item) throws ItemNotFoundException {
        if (restaurantId == null || item == null) {
            throw new IllegalArgumentException("Restaurant ID and MenuItem must not be null");
        }
        Restaurant restaurant = findRestaurantById(restaurantId)
                .orElseThrow(() -> new ItemNotFoundException("Restaurant " + restaurantId + " not found"));
        try {
            restaurant.getMenu().findItem(item.getItemId());
            restaurant.getMenu().updateItem(item);
        } catch (ItemNotFoundException e) {
            restaurant.getMenu().addItem(item);
        }
        this.repository.saveMenuItem(restaurantId, item);
    }

    public void deleteMenuItem(String restaurantId, String itemId) throws ItemNotFoundException {
        if (restaurantId == null || itemId == null) {
            throw new IllegalArgumentException("Restaurant ID and item ID must not be null");
        }
        Restaurant restaurant = findRestaurantById(restaurantId)
                .orElseThrow(() -> new ItemNotFoundException("Restaurant " + restaurantId + " not found"));
        restaurant.getMenu().removeItem(itemId);
        this.repository.deleteMenuItem(itemId);
    }

    public void persistMenuItem(Restaurant restaurant, MenuItem item) {
        if (restaurant == null || item == null) {
            throw new IllegalArgumentException("Restaurant and MenuItem must not be null");
        }
        this.repository.saveMenuItem(restaurant.getRestaurantId(), item);
    }

    public void persistMenuItemDeletion(String itemId) {
        if (itemId == null) {
            throw new IllegalArgumentException("Item ID must not be null");
        }
        this.repository.deleteMenuItem(itemId);
    }

    public void saveVoucher(Voucher voucher) {
        if (voucher == null) {
            throw new IllegalArgumentException("Voucher must not be null");
        }
        this.repository.saveVoucher(voucher);
        for (int i = 0; i < this.vouchers.size(); i++) {
            if (this.vouchers.get(i).getCode().equalsIgnoreCase(voucher.getCode())) {
                this.vouchers.set(i, voucher);
                return;
            }
        }
        this.vouchers.add(voucher);
    }

    public boolean hasCustomerUsedVoucher(Customer customer, String voucherCode) {
        return hasCustomerUsedVoucher(customer, voucherCode, null);
    }

    public boolean hasCustomerUsedVoucher(Customer customer, String voucherCode, String excludeOrderId) {
        if (customer == null || voucherCode == null || voucherCode.isBlank()) {
            return false;
        }
        String targetCode = voucherCode.trim();
        return this.orders.stream()
                .filter(order -> excludeOrderId == null || !excludeOrderId.equals(order.getOrderId()))
                .filter(order -> order.getCustomer().getUserId().equals(customer.getUserId()))
                .filter(order -> order.getStatus() != OrderStatus.CANCELLED)
                .anyMatch(order -> order.getVoucher() != null
                        && order.getVoucher().getCode().equalsIgnoreCase(targetCode));
    }

    public void deleteVoucher(String code) {
        if (code == null || code.isBlank()) {
            return;
        }
        this.repository.deleteVoucher(code.trim().toUpperCase());
        this.vouchers.removeIf(v -> v.getCode().equalsIgnoreCase(code.trim()));
    }

    public void saveMenuChangeRequest(MenuChangeRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("Menu change request must not be null");
        }
        this.repository.insertMenuChangeRequest(request);
        if (!this.menuChangeRequests.contains(request)) {
            this.menuChangeRequests.add(request);
        }
    }

    public void updateMenuChangeRequest(MenuChangeRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("Menu change request must not be null");
        }
        this.repository.updateMenuChangeRequest(request);
    }

    public List<MenuChangeRequest> findMenuChangeRequestsByRestaurant(String restaurantId) {
        if (restaurantId == null || restaurantId.isBlank()) {
            return List.of();
        }
        return this.menuChangeRequests.stream()
                .filter(request -> restaurantId.equals(request.getRestaurantId()))
                .collect(Collectors.toList());
    }

    public Optional<MenuChangeRequest> findMenuChangeRequestById(String requestId) {
        if (requestId == null || requestId.isBlank()) {
            return Optional.empty();
        }
        return this.menuChangeRequests.stream()
                .filter(request -> requestId.equals(request.getRequestId()))
                .findFirst();
    }

    public void saveOrder(Order order) {
        if (order == null) {
            throw new IllegalArgumentException("Order must not be null");
        }
        this.repository.insertOrder(order);
        if (!this.orders.contains(order)) {
            this.orders.add(order);
        }
    }

    public void updateOrder(Order order) {
        if (order == null) {
            throw new IllegalArgumentException("Order must not be null");
        }
        this.repository.updateOrder(order);
    }

    public Optional<Restaurant> findRestaurantById(String restaurantId) {
        return this.restaurants.stream()
                .filter(restaurant -> restaurant.getRestaurantId().equals(restaurantId))
                .findFirst();
    }

    public List<Restaurant> findRestaurantsByManager(Manager manager) {
        if (manager == null) {
            return List.of();
        }
        return this.restaurants.stream()
                .filter(restaurant -> restaurant.isManagedBy(manager))
                .collect(Collectors.toList());
    }

    public Optional<Voucher> findVoucherByCode(String code) {
        if (code == null) {
            return Optional.empty();
        }
        String key = code.trim();
        return this.vouchers.stream()
                .filter(voucher -> voucher.getCode().equalsIgnoreCase(key))
                .findFirst();
    }

    public Optional<Order> findOrderById(String orderId) {
        return this.orders.stream()
                .filter(order -> order.getOrderId().equals(orderId))
                .findFirst();
    }

    public List<Order> findOrdersByCustomer(Customer customer) {
        if (customer == null) {
            return List.of();
        }
        return this.orders.stream()
                .filter(order -> order.getCustomer().getUserId().equals(customer.getUserId()))
                .collect(Collectors.toList());
    }

    public List<Order> findOrdersByRestaurant(Restaurant restaurant) {
        if (restaurant == null) {
            return List.of();
        }
        return this.orders.stream()
                .filter(order -> Objects.equals(order.getRestaurant(), restaurant))
                .collect(Collectors.toList());
    }

    public List<Order> findReviewedOrdersByRestaurant(String restaurantId) {
        if (restaurantId == null || restaurantId.isBlank()) {
            return List.of();
        }
        return this.orders.stream()
                .filter(order -> order.getRestaurant() != null
                        && restaurantId.equals(order.getRestaurant().getRestaurantId())
                        && order.getReview() != null)
                .sorted((a, b) -> b.getReview().getCreatedAt().compareTo(a.getReview().getCreatedAt()))
                .collect(Collectors.toList());
    }

    public List<Order> findOrdersByDriver(Driver driver) {
        if (driver == null) {
            return List.of();
        }
        return this.orders.stream()
                .filter(order -> Objects.equals(order.getDriver(), driver))
                .collect(Collectors.toList());
    }

    public List<Order> findOrdersWaitingForDriver() {
        return this.orders.stream()
                .filter(order -> order.getStatus() == OrderStatus.WAITING_FOR_DRIVER && order.getDriver() == null)
                .collect(Collectors.toList());
    }

    public boolean hasActiveOrders(User user) {
        if (user == null) {
            return false;
        }
        return this.orders.stream()
                .filter(Order::isActive)
                .anyMatch(order -> Objects.equals(order.getCustomer(), user)
                        || Objects.equals(order.getDriver(), user));
    }

    public boolean hasActiveOrders(Restaurant restaurant) {
        if (restaurant == null) {
            return false;
        }
        return this.orders.stream()
                .filter(Order::isActive)
                .anyMatch(order -> Objects.equals(order.getRestaurant(), restaurant));
    }

    public void removeUser(User user) {
        if (user == null || !this.users.contains(user)) {
            return;
        }
        this.repository.deleteUser(user);
        this.users.remove(user);
        if (user instanceof Manager) {
            this.restaurants.stream()
                    .filter(restaurant -> restaurant.isManagedBy(user))
                    .forEach(restaurant -> restaurant.setManagerId(null));
        }
        this.orders.removeIf(order -> Objects.equals(order.getCustomer(), user));
        this.orders.stream()
                .filter(order -> Objects.equals(order.getDriver(), user))
                .forEach(order -> order.setDriver(null));
    }

    public void addRestaurant(Restaurant restaurant) {
        if (restaurant == null) {
            throw new IllegalArgumentException("Restaurant must not be null");
        }
        if (findRestaurantById(restaurant.getRestaurantId()).isPresent()) {
            throw new IllegalArgumentException("Restaurant " + restaurant.getRestaurantId() + " already exists");
        }
        this.repository.saveRestaurant(restaurant);
        this.restaurants.add(restaurant);
    }

    public void removeRestaurant(Restaurant restaurant) {
        if (restaurant == null || !this.restaurants.contains(restaurant)) {
            return;
        }
        this.repository.deleteRestaurant(restaurant.getRestaurantId());
        this.orders.removeIf(order -> Objects.equals(order.getRestaurant(), restaurant));
        this.menuChangeRequests.removeIf(request -> restaurant.getRestaurantId().equals(request.getRestaurantId()));
        if (this.restaurants.remove(restaurant)) {
            this.users.stream()
                    .filter(user -> user instanceof RestaurantStaff)
                    .map(user -> (RestaurantStaff) user)
                    .filter(staff -> restaurant.getRestaurantId().equals(staff.getRestaurantId()))
                    .forEach(staff -> staff.setRestaurantId(null));
        }
    }

    public List<RestaurantStaff> findStaffByRestaurant(String restaurantId) {
        if (restaurantId == null || restaurantId.isBlank()) {
            return List.of();
        }
        return this.users.stream()
                .filter(user -> user instanceof RestaurantStaff)
                .map(user -> (RestaurantStaff) user)
                .filter(staff -> restaurantId.equals(staff.getRestaurantId()))
                .collect(Collectors.toList());
    }

    /**
     * Computes the next collision-free numeric ID from the shared User ID sequence
     * so Staff and Chef accounts share the same User ID space (USER_&lt;id&gt; &amp; staff_&lt;id&gt;/chef_&lt;id&gt;).
     */
    public int nextUserNumericId(String usernamePrefix) {
        int maxUserId = this.users.stream()
                .mapToInt(user -> numericSuffix(user.getUserId()))
                .max()
                .orElse(0);
        int candidate = Math.max(User.getUserCount(), maxUserId) + 1;
        String normalizedPrefix = (usernamePrefix == null || usernamePrefix.isBlank())
                ? null
                : usernamePrefix.trim().toLowerCase(Locale.ROOT);
        while (findUserById("USER_" + candidate).isPresent()
                || (normalizedPrefix != null && findUserByUsername(normalizedPrefix + "_" + candidate).isPresent())) {
            candidate++;
        }
        return candidate;
    }

    public String nextUsernameWithPrefix(String prefix) {
        if (prefix == null || prefix.isBlank()) {
            throw new IllegalArgumentException("Username prefix must not be blank");
        }
        String normalizedPrefix = prefix.trim().toLowerCase(Locale.ROOT);
        return normalizedPrefix + "_" + nextUserNumericId(normalizedPrefix);
    }

    public String nextRestaurantId() {
        int max = this.restaurants.stream()
                .mapToInt(restaurant -> numericSuffix(restaurant.getRestaurantId()))
                .max()
                .orElse(0);
        return "RES_" + (max + 1);
    }

    public String nextMenuItemId() {
        int max = this.restaurants.stream()
                .flatMap(restaurant -> restaurant.getMenu().getItems().stream())
                .mapToInt(item -> numericSuffix(item.getItemId()))
                .max()
                .orElse(0);
        return "ITEM_" + (max + 1);
    }

    private static int numericSuffix(String id) {
        if (id == null) {
            return 0;
        }
        int separator = id.lastIndexOf('_');
        try {
            return Integer.parseInt(id.substring(separator + 1));
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private void seedMockData() {
        String hash = PasswordUtil.hash(DEFAULT_PASSWORD);
        Manager manager = new Manager("manager", hash, "manager@fooddelivery.com", "0901000002");
        List<User> seedUsers = List.of(
                new Customer("customer", hash, "customer@fooddelivery.com", "0901000001", "1 Dai Co Viet, Ha Noi"),
                manager,
                new Driver("driver", hash, "driver@fooddelivery.com", "0901000003", "29A-12345"),
                new Admin("admin", hash, "admin@fooddelivery.com", "0901000004")
        );
        for (User user : seedUsers) {
            this.repository.insertUser(user);
        }

        Restaurant pho = new Restaurant("RES_1", "Pho Ha Noi", "12 Ta Quang Buu, Ha Noi", manager.getUserId());
        pho.setRating(4.5f);
        Menu phoMenu = pho.getMenu();
        phoMenu.addItem(new MenuItem("ITEM_1", "Pho bo", "Beef noodle soup", 45000));
        phoMenu.addItem(new MenuItem("ITEM_2", "Pho ga", "Chicken noodle soup", 40000));
        phoMenu.addItem(new MenuItem("ITEM_3", "Quay", "Fried dough sticks", 5000));

        Restaurant bun = new Restaurant("RES_2", "Bun Cha Huong Lien", "24 Le Van Huu, Ha Noi", manager.getUserId());
        bun.setRating(4.7f);
        Menu bunMenu = bun.getMenu();
        bunMenu.addItem(new MenuItem("ITEM_4", "Bun cha", "Grilled pork with noodles", 50000));
        bunMenu.addItem(new MenuItem("ITEM_5", "Nem ran", "Fried spring rolls", 30000));
        bunMenu.addItem(new MenuItem("ITEM_6", "Tra da", "Iced tea", 5000));

        this.repository.saveRestaurant(pho);
        this.repository.saveRestaurant(bun);

        List<Voucher> seedVouchers = List.of(
                new Voucher("WELCOME10", 10000, LocalDate.now().plusMonths(3)),
                new Voucher("FREESHIP", 15000, LocalDate.now().plusMonths(1)),
                new Voucher("EXPIRED5", 5000, LocalDate.now().minusDays(1))
        );
        for (Voucher voucher : seedVouchers) {
            this.repository.saveVoucher(voucher);
        }
    }
}
