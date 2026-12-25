package com.fooddelivery.service;

import com.fooddelivery.exception.AuthenticationException;
import com.fooddelivery.exception.UserAlreadyExistsException;
import com.fooddelivery.model.order.Order;
import com.fooddelivery.model.payment.Voucher;
import com.fooddelivery.model.restaurant.Menu;
import com.fooddelivery.model.restaurant.MenuItem;
import com.fooddelivery.model.restaurant.Restaurant;
import com.fooddelivery.model.user.Admin;
import com.fooddelivery.model.user.Customer;
import com.fooddelivery.model.user.Driver;
import com.fooddelivery.model.user.RestaurantStaff;
import com.fooddelivery.model.user.User;
import com.fooddelivery.util.PasswordUtil;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

public class DataStore {
    public static final String DEFAULT_PASSWORD = "123456";

    private static DataStore instance;

    private final ObservableList<User> users = FXCollections.observableArrayList();
    private final ObservableList<Restaurant> restaurants = FXCollections.observableArrayList();
    private final ObservableList<Order> orders = FXCollections.observableArrayList();
    private final ObservableList<Voucher> vouchers = FXCollections.observableArrayList();

    DataStore() {
        seedMockData();
    }

    public static synchronized DataStore getInstance() {
        if (instance == null) {
            instance = new DataStore();
        }
        return instance;
    }

    public ObservableList<User> getUsers() { return this.users; }
    public ObservableList<Restaurant> getRestaurants() { return this.restaurants; }
    public ObservableList<Order> getOrders() { return this.orders; }
    public ObservableList<Voucher> getVouchers() { return this.vouchers; }

    public Optional<User> findUserByUsername(String username) {
        if (username == null) {
            return Optional.empty();
        }
        String key = username.trim();
        return this.users.stream()
                .filter(user -> user.getUserName().equalsIgnoreCase(key))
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
        this.users.add(user);
    }

    public Optional<Restaurant> findRestaurantById(String restaurantId) {
        return this.restaurants.stream()
                .filter(restaurant -> restaurant.getRestaurantId().equals(restaurantId))
                .findFirst();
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
        return this.orders.stream()
                .filter(order -> order.getCustomer() == customer)
                .collect(Collectors.toList());
    }

    public List<Order> findOrdersByRestaurant(Restaurant restaurant) {
        return this.orders.stream()
                .filter(order -> order.getRestaurant() == restaurant)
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
        return this.orders.stream()
                .filter(order -> order.getDriver() == driver)
                .collect(Collectors.toList());
    }

    public List<Order> findOrdersWaitingForDriver() {
        return this.orders.stream()
                .filter(order -> Order.STATUS_READY.equals(order.getStatus()) && order.getDriver() == null)
                .collect(Collectors.toList());
    }

    public boolean hasActiveOrders(User user) {
        return this.orders.stream()
                .filter(Order::isActive)
                .anyMatch(order -> order.getCustomer() == user || order.getDriver() == user);
    }

    public boolean hasActiveOrders(Restaurant restaurant) {
        return this.orders.stream()
                .filter(Order::isActive)
                .anyMatch(order -> order.getRestaurant() == restaurant);
    }

    public void removeUser(User user) {
        this.users.remove(user);
    }

    public void addRestaurant(Restaurant restaurant) {
        if (restaurant == null) {
            throw new IllegalArgumentException("Restaurant must not be null");
        }
        if (findRestaurantById(restaurant.getRestaurantId()).isPresent()) {
            throw new IllegalArgumentException("Restaurant " + restaurant.getRestaurantId() + " already exists");
        }
        this.restaurants.add(restaurant);
    }

    public void removeRestaurant(Restaurant restaurant) {
        if (this.restaurants.remove(restaurant)) {
            this.users.stream()
                    .filter(user -> user instanceof RestaurantStaff)
                    .map(user -> (RestaurantStaff) user)
                    .filter(staff -> restaurant.getRestaurantId().equals(staff.getRestaurantId()))
                    .forEach(staff -> staff.setRestaurantId(null));
        }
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
        this.users.addAll(
                new Customer("customer", hash, "customer@fooddelivery.com", "0901000001", "1 Dai Co Viet, Ha Noi"),
                new RestaurantStaff("staff", hash, "staff@fooddelivery.com", "0901000002", "Manager", "RES_1"),
                new Driver("driver", hash, "driver@fooddelivery.com", "0901000003", "29A-12345"),
                new Admin("admin", hash, "admin@fooddelivery.com", "0901000004", 1)
        );

        Restaurant pho = new Restaurant("RES_1", "Pho Ha Noi", "12 Ta Quang Buu, Ha Noi");
        pho.setRating(4.5f);
        Menu phoMenu = pho.getMenu();
        phoMenu.addItem(new MenuItem("ITEM_1", "Pho bo", "Beef noodle soup", 45000));
        phoMenu.addItem(new MenuItem("ITEM_2", "Pho ga", "Chicken noodle soup", 40000));
        phoMenu.addItem(new MenuItem("ITEM_3", "Quay", "Fried dough sticks", 5000));

        Restaurant bun = new Restaurant("RES_2", "Bun Cha Huong Lien", "24 Le Van Huu, Ha Noi");
        bun.setRating(4.7f);
        Menu bunMenu = bun.getMenu();
        bunMenu.addItem(new MenuItem("ITEM_4", "Bun cha", "Grilled pork with noodles", 50000));
        bunMenu.addItem(new MenuItem("ITEM_5", "Nem ran", "Fried spring rolls", 30000));
        bunMenu.addItem(new MenuItem("ITEM_6", "Tra da", "Iced tea", 5000));

        this.restaurants.addAll(pho, bun);

        this.vouchers.addAll(
                new Voucher("WELCOME10", 10000, LocalDate.now().plusMonths(3)),
                new Voucher("FREESHIP", 15000, LocalDate.now().plusMonths(1)),
                new Voucher("EXPIRED5", 5000, LocalDate.now().minusDays(1))
        );
    }
}
