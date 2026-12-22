package com.fooddelivery.controller;

import com.fooddelivery.MainApp;
import com.fooddelivery.exception.InvalidQuantityException;
import com.fooddelivery.exception.ItemNotFoundException;
import com.fooddelivery.model.order.Cart;
import com.fooddelivery.model.order.CartItem;
import com.fooddelivery.model.restaurant.MenuItem;
import com.fooddelivery.model.restaurant.Restaurant;
import com.fooddelivery.model.user.User;
import com.fooddelivery.service.AppSession;
import com.fooddelivery.service.DataStore;
import com.fooddelivery.util.AlertHelper;
import com.fooddelivery.util.SceneManager;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Controller for CustomerMainView.fxml handling restaurant browsing, menu filtering, and adding items to cart.
 */
public class CustomerMainController {

    @FXML
    private Label welcomeLabel;

    @FXML
    private Button trackOrdersButton;

    @FXML
    private Button viewCartButton;

    @FXML
    private Button logoutButton;

    @FXML
    private Label restaurantCountLabel;

    @FXML
    private TextField searchField;

    @FXML
    private Button clearSearchButton;

    @FXML
    private ListView<Restaurant> restaurantListView;

    @FXML
    private Label selectedRestaurantNameLabel;

    @FXML
    private Label selectedRestaurantRatingLabel;

    @FXML
    private Label selectedRestaurantAddressLabel;

    @FXML
    private TextField menuSearchField;

    @FXML
    private TableView<MenuItem> menuTableView;

    @FXML
    private TableColumn<MenuItem, String> itemNameColumn;

    @FXML
    private TableColumn<MenuItem, String> itemDescriptionColumn;

    @FXML
    private TableColumn<MenuItem, String> itemPriceColumn;

    @FXML
    private TableColumn<MenuItem, String> itemStatusColumn;

    @FXML
    private Label selectedItemLabel;

    @FXML
    private Button decreaseQtyButton;

    @FXML
    private TextField quantityField;

    @FXML
    private Button increaseQtyButton;

    @FXML
    private Button addToCartButton;

    @FXML
    private Label cartSummaryLabel;

    @FXML
    public void initialize() {
        User currentUser = AppSession.getInstance().getCurrentUser();
        if (currentUser != null) {
            welcomeLabel.setText("Hello, " + currentUser.getUserName());
        }

        setupRestaurantListView();
        setupMenuTableView();

        searchField.textProperty().addListener((obs, oldVal, newVal) -> refreshRestaurantList(newVal));
        menuSearchField.textProperty().addListener((obs, oldVal, newVal) -> refreshMenuTable());

        refreshRestaurantList("");
        refreshCartSummary();
    }

    @FXML
    private void handleClearSearch() {
        searchField.clear();
        menuSearchField.clear();
    }

    @FXML
    private void handleDecreaseQuantity() {
        int current = readQuantityOrDefault(1);
        quantityField.setText(String.valueOf(Math.max(1, current - 1)));
    }

    @FXML
    private void handleIncreaseQuantity() {
        int current = readQuantityOrDefault(0);
        quantityField.setText(String.valueOf(Math.max(1, current + 1)));
    }

    @FXML
    private void handleAddToCart() {
        Restaurant selectedRestaurant = restaurantListView.getSelectionModel().getSelectedItem();
        if (selectedRestaurant == null) {
            AlertHelper.showWarning("No Restaurant Selected", "Please select a restaurant first.");
            return;
        }

        MenuItem selectedItem = menuTableView.getSelectionModel().getSelectedItem();
        if (selectedItem == null) {
            AlertHelper.showWarning("No Dish Selected", "Please select a dish from the menu.");
            return;
        }

        AppSession session = AppSession.getInstance();
        Cart cart = session.getCurrentCart();
        if (cart == null) {
            AlertHelper.showError("Session Error", "Please sign in as a customer to add items to the cart.");
            return;
        }

        Restaurant activeRestaurant = session.getCurrentRestaurant();
        if (!cart.isEmpty() && activeRestaurant != null
                && !activeRestaurant.getRestaurantId().equals(selectedRestaurant.getRestaurantId())) {
            boolean switchConfirmed = AlertHelper.showConfirmation(
                    "Switch Restaurant?",
                    "Your cart currently has items from \"" + activeRestaurant.getName()
                            + "\". Clear the current cart and start a new order from \""
                            + selectedRestaurant.getName() + "\"?"
            );
            if (!switchConfirmed) {
                return;
            }
            cart.clear();
        }

        try {
            int addedQuantity = parseQuantity(quantityField.getText());
            addItemToCart(selectedRestaurant, cart, selectedItem, quantityField.getText());
            session.setCurrentRestaurant(selectedRestaurant);
            quantityField.setText("1");
            refreshCartSummary();
            AlertHelper.showSuccess(
                    "Added to Cart",
                    "Added " + addedQuantity + " x " + selectedItem.getName() + " to your cart."
            );
        } catch (InvalidQuantityException e) {
            AlertHelper.showError("Invalid Quantity", e.getMessage());
        } catch (ItemNotFoundException e) {
            AlertHelper.showError("Item Unavailable", e.getMessage());
        }
    }

    @FXML
    private void handleViewCart() {
        SceneManager.switchScene(SceneManager.CART_CHECKOUT_VIEW, MainApp.APP_TITLE + " - Cart & Checkout");
    }

    @FXML
    private void handleTrackOrders() {
        SceneManager.switchScene(SceneManager.ORDER_TRACKING_VIEW, MainApp.APP_TITLE + " - Track Orders");
    }

    @FXML
    private void handleLogout() {
        AppSession.getInstance().logout();
        SceneManager.switchScene(SceneManager.AUTH_VIEW, MainApp.APP_TITLE + " - Sign In");
    }

    private void setupRestaurantListView() {
        restaurantListView.setPlaceholder(new Label("No matching restaurants found."));
        restaurantListView.setCellFactory(listView -> new ListCell<>() {
            @Override
            protected void updateItem(Restaurant restaurant, boolean empty) {
                super.updateItem(restaurant, empty);
                if (empty || restaurant == null) {
                    setText(null);
                    setGraphic(null);
                    return;
                }
                Label nameLabel = new Label(restaurant.getName() + "  ★ " + String.format(Locale.US, "%.1f", restaurant.getRating()));
                nameLabel.setStyle("-fx-font-weight: bold; -fx-font-size: 14px; -fx-text-fill: #111827;");
                Label infoLabel = new Label(restaurant.getAddress() + " • " + restaurant.getMenu().getItems().size() + " dishes");
                infoLabel.setStyle("-fx-font-size: 12px; -fx-text-fill: #64748B;");
                infoLabel.setWrapText(true);
                VBox box = new VBox(3.0, nameLabel, infoLabel);
                setGraphic(box);
                setText(null);
            }
        });

        restaurantListView.getSelectionModel().selectedItemProperty().addListener((obs, oldRes, newRes) -> {
            updateSelectedRestaurantHeader(newRes);
            refreshMenuTable();
        });
    }

    private void setupMenuTableView() {
        menuTableView.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        menuTableView.setPlaceholder(new Label("No menu items match your filter."));

        itemNameColumn.setCellValueFactory(cellData ->
                new ReadOnlyStringWrapper(cellData.getValue().getName()));
        itemDescriptionColumn.setCellValueFactory(cellData ->
                new ReadOnlyStringWrapper(cellData.getValue().getDescription()));
        itemPriceColumn.setCellValueFactory(cellData ->
                new ReadOnlyStringWrapper(formatCurrency(cellData.getValue().getPrice())));
        itemStatusColumn.setCellValueFactory(cellData ->
                new ReadOnlyStringWrapper(cellData.getValue().isAvailable() ? "Available" : "Unavailable"));

        menuTableView.getSelectionModel().selectedItemProperty().addListener((obs, oldItem, newItem) -> {
            if (newItem == null) {
                selectedItemLabel.setText("Select a dish to add");
            } else {
                selectedItemLabel.setText(newItem.getName() + " (" + formatCurrency(newItem.getPrice()) + ")");
            }
        });
    }

    private void refreshRestaurantList(String keyword) {
        List<Restaurant> filtered = filterRestaurants(DataStore.getInstance().getRestaurants(), keyword);
        restaurantListView.setItems(FXCollections.observableArrayList(filtered));
        restaurantCountLabel.setText(filtered.size() + (filtered.size() == 1 ? " restaurant found" : " restaurants found"));

        if (filtered.isEmpty()) {
            restaurantListView.getSelectionModel().clearSelection();
            updateSelectedRestaurantHeader(null);
            refreshMenuTable();
            return;
        }

        Restaurant preferred = AppSession.getInstance().getCurrentRestaurant();
        if (preferred != null) {
            for (Restaurant restaurant : filtered) {
                if (restaurant.getRestaurantId().equals(preferred.getRestaurantId())) {
                    restaurantListView.getSelectionModel().select(restaurant);
                    return;
                }
            }
        }
        restaurantListView.getSelectionModel().selectFirst();
    }

    private void updateSelectedRestaurantHeader(Restaurant restaurant) {
        if (restaurant == null) {
            selectedRestaurantNameLabel.setText("No restaurant selected");
            selectedRestaurantRatingLabel.setText("★ 0.0");
            selectedRestaurantAddressLabel.setText("Try clearing or adjusting your search keyword.");
            return;
        }
        selectedRestaurantNameLabel.setText(restaurant.getName());
        selectedRestaurantRatingLabel.setText("★ " + String.format(Locale.US, "%.1f", restaurant.getRating()));
        selectedRestaurantAddressLabel.setText(restaurant.getAddress());
    }

    private void refreshMenuTable() {
        Restaurant selected = restaurantListView.getSelectionModel().getSelectedItem();
        if (selected == null) {
            menuTableView.getItems().clear();
            selectedItemLabel.setText("Select a dish to add");
            return;
        }
        List<MenuItem> filteredItems = filterMenuItems(selected.getMenu().getItems(), menuSearchField.getText());
        menuTableView.setItems(FXCollections.observableArrayList(filteredItems));
        if (!filteredItems.isEmpty()) {
            menuTableView.getSelectionModel().selectFirst();
        } else {
            selectedItemLabel.setText("Select a dish to add");
        }
    }

    private void refreshCartSummary() {
        AppSession session = AppSession.getInstance();
        Cart cart = session.getCurrentCart();
        int totalQty = getTotalCartQuantity(cart);
        viewCartButton.setText("Cart (" + totalQty + ")");

        if (cart == null || cart.isEmpty()) {
            cartSummaryLabel.setText("Cart is currently empty. Select a dish and click Add to Cart.");
            return;
        }
        Restaurant activeRestaurant = session.getCurrentRestaurant();
        String restaurantName = activeRestaurant != null ? activeRestaurant.getName() : "Selected restaurant";
        cartSummaryLabel.setText(
                "Current Cart (" + restaurantName + "): " + totalQty
                        + (totalQty == 1 ? " item" : " items")
                        + " • Subtotal: " + formatCurrency(cart.calculateTotal())
        );
    }

    private int readQuantityOrDefault(int fallback) {
        String text = quantityField.getText();
        if (text == null || text.trim().isEmpty()) {
            return fallback;
        }
        try {
            return Integer.parseInt(text.trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    static List<Restaurant> filterRestaurants(List<Restaurant> restaurants, String keyword) {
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

    private static boolean hasMatchingMenuItem(Restaurant restaurant, String query) {
        for (MenuItem item : restaurant.getMenu().getItems()) {
            if (containsIgnoreCase(item.getName(), query) || containsIgnoreCase(item.getDescription(), query)) {
                return true;
            }
        }
        return false;
    }

    static List<MenuItem> filterMenuItems(List<MenuItem> items, String keyword) {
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

    static int parseQuantity(String rawText) throws InvalidQuantityException {
        if (rawText == null || rawText.trim().isEmpty()) {
            throw new InvalidQuantityException("Please enter a valid positive integer quantity.");
        }
        try {
            return Integer.parseInt(rawText.trim());
        } catch (NumberFormatException e) {
            throw new InvalidQuantityException("Quantity must be a whole number.");
        }
    }

    static void addItemToCart(Restaurant restaurant, Cart cart, MenuItem selectedItem, String quantityText)
            throws InvalidQuantityException, ItemNotFoundException {
        if (restaurant == null || cart == null || selectedItem == null) {
            throw new IllegalArgumentException("Restaurant, cart, and menu item must not be null.");
        }
        int quantity = parseQuantity(quantityText);
        MenuItem verified = restaurant.getMenu().findItem(selectedItem.getItemId());
        if (!verified.isAvailable()) {
            throw new ItemNotFoundException(verified.getName() + " is currently unavailable.");
        }
        cart.addItem(verified, quantity);
    }

    static int getTotalCartQuantity(Cart cart) {
        if (cart == null) {
            return 0;
        }
        int total = 0;
        for (CartItem item : cart.getItems()) {
            total += item.getQuantity();
        }
        return total;
    }

    static String formatCurrency(double amount) {
        return String.format(Locale.US, "%,.0f VND", amount);
    }

    private static boolean containsIgnoreCase(String value, String lowerQuery) {
        return value != null && value.toLowerCase(Locale.ROOT).contains(lowerQuery);
    }
}
