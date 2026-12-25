package com.fooddelivery.database;

import com.fooddelivery.exception.ItemNotFoundException;
import com.fooddelivery.model.order.Order;
import com.fooddelivery.model.order.OrderItem;
import com.fooddelivery.model.payment.Payment;
import com.fooddelivery.model.payment.Review;
import com.fooddelivery.model.payment.Voucher;
import com.fooddelivery.model.restaurant.MenuItem;
import com.fooddelivery.model.restaurant.Restaurant;
import com.fooddelivery.model.user.Admin;
import com.fooddelivery.model.user.Customer;
import com.fooddelivery.model.user.Driver;
import com.fooddelivery.model.user.RestaurantStaff;
import com.fooddelivery.model.user.User;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * JDBC repository responsible for persisting and loading domain entities in SQLite.
 */
public class SqliteRepository {
    private static final String TYPE_CUSTOMER = "CUSTOMER";
    private static final String TYPE_STAFF = "RESTAURANT_STAFF";
    private static final String TYPE_DRIVER = "DRIVER";
    private static final String TYPE_ADMIN = "ADMIN";

    private final DatabaseManager databaseManager;

    public SqliteRepository(DatabaseManager databaseManager) {
        if (databaseManager == null) {
            throw new IllegalArgumentException("DatabaseManager must not be null");
        }
        this.databaseManager = databaseManager;
    }

    public boolean isEmpty() {
        return this.databaseManager.query(conn ->
                countRows(conn, "users") == 0
                        && countRows(conn, "restaurants") == 0
                        && countRows(conn, "vouchers") == 0
        );
    }

    public List<User> loadUsers() {
        String sql = "SELECT user_id, user_type, username, password_hash, email, phone, "
                + "delivery_address, staff_id, staff_role, vehicle_number, driver_available, admin_level, "
                + "restaurant_id, locked FROM users ORDER BY rowid";
        return this.databaseManager.query(conn -> {
            List<User> result = new ArrayList<>();
            try (PreparedStatement ps = conn.prepareStatement(sql);
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.add(mapUser(rs));
                }
            }
            return result;
        });
    }

    public void insertUser(User user) {
        String sql = "INSERT INTO users (user_id, user_type, username, password_hash, email, phone, "
                + "delivery_address, staff_id, staff_role, vehicle_number, driver_available, admin_level, "
                + "restaurant_id, locked) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        this.databaseManager.execute(conn -> {
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                bindUserInsert(ps, user);
                ps.executeUpdate();
            }
        });
    }

    public void updateUser(User user) {
        String sql = "UPDATE users SET user_type = ?, username = ?, password_hash = ?, email = ?, phone = ?, "
                + "delivery_address = ?, staff_id = ?, staff_role = ?, vehicle_number = ?, "
                + "driver_available = ?, admin_level = ?, restaurant_id = ?, locked = ? WHERE user_id = ?";
        this.databaseManager.execute(conn -> {
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, resolveUserType(user));
                ps.setString(2, user.getUserName());
                ps.setString(3, user.getPasswordHash());
                ps.setString(4, user.getEmail());
                ps.setString(5, user.getPhone());
                bindRoleSpecificColumns(ps, user, 6);
                ps.setString(14, user.getUserId());
                ps.executeUpdate();
            }
        });
    }

    public void deleteUser(User user) {
        this.databaseManager.inTransaction(conn -> {
            executeUpdate(conn, "UPDATE orders SET driver_id = NULL WHERE driver_id = ?", user.getUserId());
            executeUpdate(conn, "DELETE FROM orders WHERE customer_id = ?", user.getUserId());
            executeUpdate(conn, "DELETE FROM users WHERE user_id = ?", user.getUserId());
        });
    }

    public List<Restaurant> loadRestaurants() {
        String resSql = "SELECT restaurant_id, name, address, rating FROM restaurants ORDER BY rowid";
        String itemSql = "SELECT item_id, restaurant_id, name, description, price, is_available "
                + "FROM menu_items ORDER BY rowid";

        return this.databaseManager.query(conn -> {
            List<Restaurant> restaurants = new ArrayList<>();
            Map<String, Restaurant> byId = new HashMap<>();

            try (PreparedStatement ps = conn.prepareStatement(resSql);
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Restaurant restaurant = new Restaurant(
                            rs.getString("restaurant_id"),
                            rs.getString("name"),
                            rs.getString("address")
                    );
                    restaurant.setRating(rs.getFloat("rating"));
                    restaurants.add(restaurant);
                    byId.put(restaurant.getRestaurantId(), restaurant);
                }
            }

            try (PreparedStatement ps = conn.prepareStatement(itemSql);
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Restaurant owner = byId.get(rs.getString("restaurant_id"));
                    if (owner != null) {
                        MenuItem item = new MenuItem(
                                rs.getString("item_id"),
                                rs.getString("name"),
                                rs.getString("description"),
                                rs.getDouble("price"),
                                rs.getInt("is_available") != 0
                        );
                        owner.getMenu().addItem(item);
                    }
                }
            }
            return restaurants;
        });
    }

    public void saveRestaurant(Restaurant restaurant) {
        if (restaurant == null) {
            throw new IllegalArgumentException("Restaurant must not be null");
        }
        String resSql = "INSERT INTO restaurants (restaurant_id, name, address, rating) VALUES (?, ?, ?, ?) "
                + "ON CONFLICT(restaurant_id) DO UPDATE SET "
                + "name = excluded.name, address = excluded.address, rating = excluded.rating";
        this.databaseManager.inTransaction(conn -> {
            try (PreparedStatement ps = conn.prepareStatement(resSql)) {
                ps.setString(1, restaurant.getRestaurantId());
                ps.setString(2, restaurant.getName());
                ps.setString(3, restaurant.getAddress());
                ps.setFloat(4, restaurant.getRating());
                ps.executeUpdate();
            }
            for (MenuItem item : restaurant.getMenu().getItems()) {
                upsertMenuItem(conn, restaurant.getRestaurantId(), item);
            }
        });
    }

    public void deleteRestaurant(String restaurantId) {
        this.databaseManager.inTransaction(conn -> {
            executeUpdate(conn, "UPDATE users SET restaurant_id = NULL WHERE restaurant_id = ?", restaurantId);
            executeUpdate(conn, "DELETE FROM orders WHERE restaurant_id = ?", restaurantId);
            executeUpdate(conn, "DELETE FROM restaurants WHERE restaurant_id = ?", restaurantId);
        });
    }

    public void saveMenuItem(String restaurantId, MenuItem item) {
        this.databaseManager.execute(conn -> upsertMenuItem(conn, restaurantId, item));
    }

    public void deleteMenuItem(String itemId) {
        String sql = "DELETE FROM menu_items WHERE item_id = ?";
        this.databaseManager.execute(conn -> {
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, itemId);
                ps.executeUpdate();
            }
        });
    }

    public List<Voucher> loadVouchers() {
        String sql = "SELECT code, discount_amount, expiry_date FROM vouchers ORDER BY rowid";
        return this.databaseManager.query(conn -> {
            List<Voucher> vouchers = new ArrayList<>();
            try (PreparedStatement ps = conn.prepareStatement(sql);
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    vouchers.add(new Voucher(
                            rs.getString("code"),
                            rs.getDouble("discount_amount"),
                            LocalDate.parse(rs.getString("expiry_date"))
                    ));
                }
            }
            return vouchers;
        });
    }

    public void saveVoucher(Voucher voucher) {
        String sql = "INSERT INTO vouchers (code, discount_amount, expiry_date) VALUES (?, ?, ?) "
                + "ON CONFLICT(code) DO UPDATE SET "
                + "discount_amount = excluded.discount_amount, expiry_date = excluded.expiry_date";
        this.databaseManager.execute(conn -> {
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, voucher.getCode());
                ps.setDouble(2, voucher.getDiscountAmount());
                ps.setString(3, voucher.getExpiryDate().toString());
                ps.executeUpdate();
            }
        });
    }

    public void deleteVoucher(String code) {
        this.databaseManager.inTransaction(conn -> {
            executeUpdate(conn, "UPDATE orders SET voucher_code = NULL WHERE UPPER(voucher_code) = UPPER(?)", code);
            executeUpdate(conn, "DELETE FROM vouchers WHERE UPPER(code) = UPPER(?)", code);
        });
    }

    public List<Order> loadOrders(List<User> users, List<Restaurant> restaurants, List<Voucher> vouchers) {
        Map<String, Customer> customersById = new HashMap<>();
        Map<String, Driver> driversById = new HashMap<>();
        for (User user : users) {
            if (user instanceof Customer customer) {
                customersById.put(customer.getUserId(), customer);
            } else if (user instanceof Driver driver) {
                driversById.put(driver.getUserId(), driver);
            }
        }
        Map<String, Restaurant> restaurantsById = new HashMap<>();
        for (Restaurant restaurant : restaurants) {
            restaurantsById.put(restaurant.getRestaurantId(), restaurant);
        }
        Map<String, Voucher> vouchersByCode = new HashMap<>();
        for (Voucher voucher : vouchers) {
            vouchersByCode.put(voucher.getCode().toUpperCase(), voucher);
        }

        return this.databaseManager.query(conn -> {
            Map<String, List<OrderItem>> itemsByOrderId = loadOrderItems(conn, restaurantsById);
            Map<String, Payment> paymentsByOrderId = loadPayments(conn);
            Map<String, Review> reviewsByOrderId = loadReviews(conn);

            String sql = "SELECT order_id, order_date, customer_id, restaurant_id, "
                    + "delivery_address, status, voucher_code, discount_amount, driver_id FROM orders ORDER BY rowid";
            List<Order> orders = new ArrayList<>();
            try (PreparedStatement ps = conn.prepareStatement(sql);
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String orderId = rs.getString("order_id");
                    Customer customer = customersById.get(rs.getString("customer_id"));
                    Restaurant restaurant = restaurantsById.get(rs.getString("restaurant_id"));
                    List<OrderItem> items = itemsByOrderId.get(orderId);
                    if (customer == null || restaurant == null || items == null || items.isEmpty()) {
                        continue;
                    }
                    String voucherCode = rs.getString("voucher_code");
                    Voucher voucher = voucherCode == null ? null : vouchersByCode.get(voucherCode.toUpperCase());
                    double discountAmount = rs.getDouble("discount_amount");
                    if (discountAmount == 0.0 && voucher != null) {
                        double subtotal = items.stream().mapToDouble(OrderItem::getSubtotal).sum();
                        discountAmount = Math.min(voucher.getDiscountAmount(), subtotal);
                    }
                    Order order = Order.reconstitute(
                            orderId,
                            LocalDateTime.parse(rs.getString("order_date")),
                            customer,
                            restaurant,
                            rs.getString("delivery_address"),
                            items,
                            rs.getString("status"),
                            voucher,
                            discountAmount,
                            paymentsByOrderId.get(orderId),
                            reviewsByOrderId.get(orderId)
                    );
                    order.setDriver(driversById.get(rs.getString("driver_id")));
                    orders.add(order);
                }
            }
            return orders;
        });
    }

    public void insertOrder(Order order) {
        String orderSql = "INSERT INTO orders (order_id, order_date, customer_id, restaurant_id, "
                + "delivery_address, status, voucher_code, discount_amount, driver_id) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)";
        String itemSql = "INSERT INTO order_items (order_id, item_id, item_name, quantity, unit_price) "
                + "VALUES (?, ?, ?, ?, ?)";

        this.databaseManager.inTransaction(conn -> {
            try (PreparedStatement ps = conn.prepareStatement(orderSql)) {
                ps.setString(1, order.getOrderId());
                ps.setString(2, order.getOrderDate().toString());
                ps.setString(3, order.getCustomer().getUserId());
                ps.setString(4, order.getRestaurant().getRestaurantId());
                ps.setString(5, order.getDeliveryAddress());
                ps.setString(6, order.getStatus());
                if (order.getVoucher() != null) {
                    ps.setString(7, order.getVoucher().getCode());
                } else {
                    ps.setNull(7, Types.VARCHAR);
                }
                ps.setDouble(8, order.getDiscount());
                setNullableString(ps, 9, order.getDriver() == null ? null : order.getDriver().getUserId());
                ps.executeUpdate();
            }

            try (PreparedStatement ps = conn.prepareStatement(itemSql)) {
                for (OrderItem item : order.getItems()) {
                    ps.setString(1, order.getOrderId());
                    ps.setString(2, item.getMenuItem().getItemId());
                    ps.setString(3, item.getMenuItem().getName());
                    ps.setInt(4, item.getQuantity());
                    ps.setDouble(5, item.getUnitPrice());
                    ps.addBatch();
                }
                ps.executeBatch();
            }

            if (order.getPayment() != null) {
                upsertPayment(conn, order.getOrderId(), order.getPayment());
            }
            if (order.getReview() != null) {
                upsertReview(conn, order.getOrderId(), order.getReview());
            }
        });
    }

    public void updateOrder(Order order) {
        String orderSql = "UPDATE orders SET delivery_address = ?, status = ?, voucher_code = ?, "
                + "discount_amount = ?, driver_id = ? WHERE order_id = ?";
        this.databaseManager.inTransaction(conn -> {
            try (PreparedStatement ps = conn.prepareStatement(orderSql)) {
                ps.setString(1, order.getDeliveryAddress());
                ps.setString(2, order.getStatus());
                if (order.getVoucher() != null) {
                    ps.setString(3, order.getVoucher().getCode());
                } else {
                    ps.setNull(3, Types.VARCHAR);
                }
                ps.setDouble(4, order.getDiscount());
                setNullableString(ps, 5, order.getDriver() == null ? null : order.getDriver().getUserId());
                ps.setString(6, order.getOrderId());
                ps.executeUpdate();
            }

            if (order.getPayment() != null) {
                upsertPayment(conn, order.getOrderId(), order.getPayment());
            }
            if (order.getReview() != null) {
                upsertReview(conn, order.getOrderId(), order.getReview());
            }
        });
    }

    private void executeUpdate(Connection conn, String sql, String param) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, param);
            ps.executeUpdate();
        }
    }

    private void setNullableString(PreparedStatement ps, int index, String value) throws SQLException {
        if (value == null) {
            ps.setNull(index, Types.VARCHAR);
        } else {
            ps.setString(index, value);
        }
    }

    private int countRows(Connection conn, String tableName) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement("SELECT COUNT(*) FROM " + tableName);
             ResultSet rs = ps.executeQuery()) {
            return rs.next() ? rs.getInt(1) : 0;
        }
    }

    private void upsertMenuItem(Connection conn, String restaurantId, MenuItem item) throws SQLException {
        String sql = "INSERT INTO menu_items (item_id, restaurant_id, name, description, price, is_available) "
                + "VALUES (?, ?, ?, ?, ?, ?) "
                + "ON CONFLICT(item_id) DO UPDATE SET "
                + "restaurant_id = excluded.restaurant_id, name = excluded.name, "
                + "description = excluded.description, price = excluded.price, is_available = excluded.is_available";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, item.getItemId());
            ps.setString(2, restaurantId);
            ps.setString(3, item.getName());
            ps.setString(4, item.getDescription());
            ps.setDouble(5, item.getPrice());
            ps.setInt(6, item.isAvailable() ? 1 : 0);
            ps.executeUpdate();
        }
    }

    private void upsertPayment(Connection conn, String orderId, Payment payment) throws SQLException {
        String sql = "INSERT INTO payments (payment_id, order_id, amount, payment_date, status) "
                + "VALUES (?, ?, ?, ?, ?) "
                + "ON CONFLICT(order_id) DO UPDATE SET "
                + "payment_id = excluded.payment_id, amount = excluded.amount, "
                + "payment_date = excluded.payment_date, status = excluded.status";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, payment.getPaymentId());
            ps.setString(2, orderId);
            ps.setDouble(3, payment.getAmount());
            ps.setString(4, payment.getPaymentDate().toString());
            ps.setString(5, payment.getStatus());
            ps.executeUpdate();
        }
    }

    private void upsertReview(Connection conn, String orderId, Review review) throws SQLException {
        String sql = "INSERT INTO reviews (review_id, order_id, rating, comment, created_at) "
                + "VALUES (?, ?, ?, ?, ?) "
                + "ON CONFLICT(order_id) DO UPDATE SET "
                + "review_id = excluded.review_id, rating = excluded.rating, "
                + "comment = excluded.comment, created_at = excluded.created_at";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, review.getReviewId());
            ps.setString(2, orderId);
            ps.setInt(3, review.getRating());
            ps.setString(4, review.getComment());
            ps.setString(5, review.getCreatedAt().toString());
            ps.executeUpdate();
        }
    }

    private Map<String, List<OrderItem>> loadOrderItems(Connection conn, Map<String, Restaurant> restaurantsById)
            throws SQLException {
        String sql = "SELECT oi.order_id, o.restaurant_id, oi.item_id, oi.item_name, oi.quantity, oi.unit_price "
                + "FROM order_items oi JOIN orders o ON oi.order_id = o.order_id ORDER BY oi.id";
        Map<String, List<OrderItem>> itemsByOrderId = new HashMap<>();
        try (PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                String orderId = rs.getString("order_id");
                String restaurantId = rs.getString("restaurant_id");
                String itemId = rs.getString("item_id");
                String itemName = rs.getString("item_name");
                int quantity = rs.getInt("quantity");
                double unitPrice = rs.getDouble("unit_price");

                MenuItem menuItem = resolveMenuItem(restaurantsById.get(restaurantId), itemId, itemName, unitPrice);
                itemsByOrderId.computeIfAbsent(orderId, k -> new ArrayList<>())
                        .add(new OrderItem(menuItem, quantity, unitPrice));
            }
        }
        return itemsByOrderId;
    }

    private MenuItem resolveMenuItem(Restaurant restaurant, String itemId, String itemName, double unitPrice) {
        if (restaurant != null) {
            try {
                return restaurant.getMenu().findItem(itemId);
            } catch (ItemNotFoundException ignored) {
                // Historical order item was later removed from the restaurant's menu; construct snapshot.
            }
        }
        return new MenuItem(itemId, itemName, "", unitPrice, false);
    }

    private Map<String, Payment> loadPayments(Connection conn) throws SQLException {
        String sql = "SELECT payment_id, order_id, amount, payment_date, status FROM payments";
        Map<String, Payment> payments = new HashMap<>();
        try (PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                payments.put(
                        rs.getString("order_id"),
                        Payment.reconstitute(
                                rs.getString("payment_id"),
                                rs.getDouble("amount"),
                                LocalDateTime.parse(rs.getString("payment_date")),
                                rs.getString("status")
                        )
                );
            }
        }
        return payments;
    }

    private Map<String, Review> loadReviews(Connection conn) throws SQLException {
        String sql = "SELECT review_id, order_id, rating, comment, created_at FROM reviews";
        Map<String, Review> reviews = new HashMap<>();
        try (PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                reviews.put(
                        rs.getString("order_id"),
                        Review.reconstitute(
                                rs.getString("review_id"),
                                rs.getInt("rating"),
                                rs.getString("comment"),
                                LocalDateTime.parse(rs.getString("created_at"))
                        )
                );
            }
        }
        return reviews;
    }

    private void bindUserInsert(PreparedStatement ps, User user) throws SQLException {
        ps.setString(1, user.getUserId());
        ps.setString(2, resolveUserType(user));
        ps.setString(3, user.getUserName());
        ps.setString(4, user.getPasswordHash());
        ps.setString(5, user.getEmail());
        ps.setString(6, user.getPhone());
        bindRoleSpecificColumns(ps, user, 7);
    }

    private void bindRoleSpecificColumns(PreparedStatement ps, User user, int startIndex) throws SQLException {
        ps.setNull(startIndex, Types.VARCHAR);
        ps.setNull(startIndex + 1, Types.VARCHAR);
        ps.setNull(startIndex + 2, Types.VARCHAR);
        ps.setNull(startIndex + 3, Types.VARCHAR);
        ps.setInt(startIndex + 4, 0);
        ps.setInt(startIndex + 5, 0);
        ps.setNull(startIndex + 6, Types.VARCHAR);
        ps.setInt(startIndex + 7, user.isLocked() ? 1 : 0);

        if (user instanceof Customer customer) {
            ps.setString(startIndex, customer.getDeliveryAddress());
        } else if (user instanceof RestaurantStaff staff) {
            ps.setString(startIndex + 1, staff.getStaffId());
            ps.setString(startIndex + 2, staff.getStaffRole());
            setNullableString(ps, startIndex + 6, staff.hasRestaurant() ? staff.getRestaurantId() : null);
        } else if (user instanceof Driver driver) {
            ps.setString(startIndex + 3, driver.getVehicleNumber());
            ps.setInt(startIndex + 4, driver.getAvailable() ? 1 : 0);
        } else if (user instanceof Admin admin) {
            ps.setInt(startIndex + 5, admin.getAdminLevel());
        }
    }

    private String resolveUserType(User user) {
        if (user instanceof Customer) {
            return TYPE_CUSTOMER;
        }
        if (user instanceof RestaurantStaff) {
            return TYPE_STAFF;
        }
        if (user instanceof Driver) {
            return TYPE_DRIVER;
        }
        if (user instanceof Admin) {
            return TYPE_ADMIN;
        }
        throw new IllegalArgumentException("Unsupported user type: " + user.getClass().getName());
    }

    private User mapUser(ResultSet rs) throws SQLException {
        User user = mapUserByType(rs);
        user.setLocked(rs.getInt("locked") != 0);
        if (user instanceof RestaurantStaff staff) {
            staff.setRestaurantId(rs.getString("restaurant_id"));
        }
        return user;
    }

    private User mapUserByType(ResultSet rs) throws SQLException {
        String userId = rs.getString("user_id");
        String userType = rs.getString("user_type");
        String username = rs.getString("username");
        String passwordHash = rs.getString("password_hash");
        String email = rs.getString("email");
        String phone = rs.getString("phone");

        switch (userType) {
            case TYPE_CUSTOMER:
                return new Customer(userId, username, passwordHash, email, phone, rs.getString("delivery_address"));
            case TYPE_STAFF:
                return new RestaurantStaff(
                        userId,
                        rs.getString("staff_id"),
                        username,
                        passwordHash,
                        email,
                        phone,
                        rs.getString("staff_role")
                );
            case TYPE_DRIVER:
                return new Driver(
                        userId,
                        username,
                        passwordHash,
                        email,
                        phone,
                        rs.getString("vehicle_number"),
                        rs.getInt("driver_available") != 0
                );
            case TYPE_ADMIN:
                return new Admin(userId, username, passwordHash, email, phone, rs.getInt("admin_level"));
            default:
                throw new IllegalStateException("Unknown user_type in database: " + userType);
        }
    }
}
