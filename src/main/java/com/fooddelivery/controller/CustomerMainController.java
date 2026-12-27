package com.fooddelivery.controller;

import com.fooddelivery.MainApp;
import com.fooddelivery.exception.InvalidQuantityException;
import com.fooddelivery.exception.ItemNotFoundException;
import com.fooddelivery.model.order.Cart;
import com.fooddelivery.model.order.Order;
import com.fooddelivery.model.payment.Review;
import com.fooddelivery.model.restaurant.MenuItem;
import com.fooddelivery.model.restaurant.Restaurant;
import com.fooddelivery.model.user.User;
import com.fooddelivery.service.AppSession;
import com.fooddelivery.service.CartService;
import com.fooddelivery.service.DataStore;
import com.fooddelivery.service.MenuService;
import com.fooddelivery.util.AlertHelper;
import com.fooddelivery.util.FormatUtil;
import com.fooddelivery.util.SceneManager;
import com.fooddelivery.util.ViewRefresher;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

/**
 * Controller for CustomerMainView.fxml handling restaurant browsing, menu filtering, and adding items to cart.
 */
public class CustomerMainController {
    private static final DateTimeFormatter REVIEW_DATE_FORMAT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final MenuService menuService = new MenuService();
    private final CartService cartService = new CartService();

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
    private TabPane restaurantTabPane;

    @FXML
    private Tab menuTab;

    @FXML
    private Tab reviewsTab;

    @FXML
    private Label reviewsSummaryLabel;

    @FXML
    private ListView<Order> reviewsListView;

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
        setupReviewsListView();

        searchField.textProperty().addListener((obs, oldVal, newVal) -> refreshRestaurantList(newVal));
        menuSearchField.textProperty().addListener((obs, oldVal, newVal) -> refreshMenuTable());

        refreshRestaurantList("");
        refreshCartSummary();
        ViewRefresher.attach(restaurantListView, this::refreshLiveData);
    }

    private void refreshLiveData() {
        if (!DataStore.getInstance().syncFromDatabase()) {
            return;
        }
        Restaurant selectedRes = restaurantListView.getSelectionModel().getSelectedItem();
        String selectedResId = selectedRes == null ? null : selectedRes.getRestaurantId();
        MenuItem selectedItem = menuTableView.getSelectionModel().getSelectedItem();
        String selectedItemId = selectedItem == null ? null : selectedItem.getItemId();

        refreshRestaurantList(searchField.getText(), selectedResId, selectedItemId);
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

        try {
            int addedQuantity = this.cartService.addItemToCart(
                    selectedRestaurant,
                    cart,
                    selectedItem,
                    quantityField.getText()
            );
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
            refreshReviewsList(newRes);
        });
    }

    private void setupReviewsListView() {
        reviewsListView.setPlaceholder(new Label("No customer reviews for this restaurant yet."));
        reviewsListView.setCellFactory(listView -> new ListCell<>() {
            @Override
            protected void updateItem(Order order, boolean empty) {
                super.updateItem(order, empty);
                if (empty || order == null || order.getReview() == null) {
                    setText(null);
                    setGraphic(null);
                    return;
                }
                Review review = order.getReview();
                String reviewerName = order.getCustomer() != null ? order.getCustomer().getUserName() : "Customer";

                Label userLabel = new Label(reviewerName);
                userLabel.setStyle("-fx-font-weight: bold; -fx-font-size: 13.5px; -fx-text-fill: #111827;");

                Label starsLabel = new Label(formatStarRating(review.getRating()));
                starsLabel.setStyle("-fx-font-weight: bold; -fx-font-size: 12.5px; -fx-text-fill: #B45309;");

                Region spacer = new Region();
                HBox.setHgrow(spacer, Priority.ALWAYS);

                Label dateLabel = new Label(review.getCreatedAt().format(REVIEW_DATE_FORMAT));
                dateLabel.setStyle("-fx-font-size: 11.5px; -fx-text-fill: #64748B;");

                HBox header = new HBox(8.0, userLabel, starsLabel, spacer, dateLabel);

                String rawComment = review.getComment();
                boolean hasComment = rawComment != null && !rawComment.isBlank();
                Label commentLabel = new Label(hasComment ? rawComment : "No written comment.");
                commentLabel.setWrapText(true);
                commentLabel.setStyle(hasComment
                        ? "-fx-font-size: 13px; -fx-text-fill: #334155;"
                        : "-fx-font-size: 12.5px; -fx-text-fill: #94A3B8; -fx-font-style: italic;");

                VBox box = new VBox(4.0, header, commentLabel);
                setGraphic(box);
                setText(null);
            }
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
                new ReadOnlyStringWrapper(FormatUtil.formatCurrency(cellData.getValue().getPrice())));
        itemStatusColumn.setCellValueFactory(cellData ->
                new ReadOnlyStringWrapper(cellData.getValue().isAvailable() ? "Available" : "Unavailable"));

        menuTableView.getSelectionModel().selectedItemProperty().addListener((obs, oldItem, newItem) -> {
            if (newItem == null) {
                selectedItemLabel.setText("Select a dish to add");
            } else {
                selectedItemLabel.setText(newItem.getName() + " (" + FormatUtil.formatCurrency(newItem.getPrice()) + ")");
            }
        });
    }

    private void refreshRestaurantList(String keyword) {
        Restaurant current = restaurantListView.getSelectionModel().getSelectedItem();
        String currentId = current == null ? null : current.getRestaurantId();
        refreshRestaurantList(keyword, currentId, null);
    }

    private void refreshRestaurantList(String keyword, String preferredRestaurantId, String preferredItemId) {
        List<Restaurant> filtered = this.menuService.searchRestaurants(keyword);
        restaurantListView.setItems(FXCollections.observableArrayList(filtered));
        restaurantCountLabel.setText(filtered.size() + (filtered.size() == 1 ? " restaurant found" : " restaurants found"));

        if (filtered.isEmpty()) {
            restaurantListView.getSelectionModel().clearSelection();
            updateSelectedRestaurantHeader(null);
            refreshMenuTable(null);
            refreshReviewsList(null);
            return;
        }

        String targetId = preferredRestaurantId;
        if (targetId == null) {
            Restaurant preferred = AppSession.getInstance().getCurrentRestaurant();
            targetId = preferred == null ? null : preferred.getRestaurantId();
        }
        Restaurant selected = filtered.get(0);
        if (targetId != null) {
            for (Restaurant restaurant : filtered) {
                if (restaurant.getRestaurantId().equals(targetId)) {
                    selected = restaurant;
                    break;
                }
            }
        }
        restaurantListView.getSelectionModel().select(selected);
        updateSelectedRestaurantHeader(selected);
        refreshMenuTable(preferredItemId);
        refreshReviewsList(selected);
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
        refreshMenuTable(null);
    }

    private void refreshMenuTable(String preferredItemId) {
        Restaurant selected = restaurantListView.getSelectionModel().getSelectedItem();
        if (selected == null) {
            menuTableView.getItems().clear();
            selectedItemLabel.setText("Select a dish to add");
            return;
        }
        List<MenuItem> filteredItems = MenuService.filterMenuItems(selected.getMenu().getItems(), menuSearchField.getText());
        menuTableView.setItems(FXCollections.observableArrayList(filteredItems));
        if (!filteredItems.isEmpty()) {
            int selectIndex = 0;
            if (preferredItemId != null) {
                for (int i = 0; i < filteredItems.size(); i++) {
                    if (filteredItems.get(i).getItemId().equals(preferredItemId)) {
                        selectIndex = i;
                        break;
                    }
                }
            }
            menuTableView.getSelectionModel().select(selectIndex);
        } else {
            selectedItemLabel.setText("Select a dish to add");
        }
    }

    private void refreshReviewsList(Restaurant restaurant) {
        if (restaurant == null) {
            reviewsTab.setText("Reviews (0)");
            reviewsSummaryLabel.setText("Select a restaurant to view customer reviews.");
            reviewsListView.getItems().clear();
            return;
        }

        List<Order> reviewedOrders = this.menuService.getReviewedOrders(restaurant.getRestaurantId());
        reviewsTab.setText("Reviews (" + reviewedOrders.size() + ")");
        if (reviewedOrders.isEmpty()) {
            reviewsSummaryLabel.setText("No customer reviews yet for this restaurant.");
            reviewsListView.getItems().clear();
            return;
        }

        double avg = this.menuService.calculateAverageRating(restaurant, reviewedOrders);
        reviewsSummaryLabel.setText(
                "Average rating: ★ " + String.format(Locale.US, "%.1f", avg)
                        + " from " + reviewedOrders.size()
                        + (reviewedOrders.size() == 1 ? " customer review" : " customer reviews")
        );
        reviewsListView.setItems(FXCollections.observableArrayList(reviewedOrders));
    }

    private void refreshCartSummary() {
        AppSession session = AppSession.getInstance();
        Cart cart = session.getCurrentCart();
        int totalQty = CartService.getTotalQuantity(cart);
        viewCartButton.setText("Cart (" + totalQty + ")");

        if (cart == null || cart.isEmpty()) {
            cartSummaryLabel.setText("Cart is currently empty. Select a dish and click Add to Cart.");
            return;
        }
        List<Restaurant> storesInCart = this.cartService.findRestaurantsInCart(cart);
        String storeSummary;
        if (storesInCart.isEmpty()) {
            Restaurant activeRestaurant = session.getCurrentRestaurant();
            storeSummary = activeRestaurant != null ? activeRestaurant.getName() : "Selected restaurant";
        } else if (storesInCart.size() == 1) {
            storeSummary = storesInCart.get(0).getName();
        } else {
            String names = storesInCart.stream()
                    .map(Restaurant::getName)
                    .collect(Collectors.joining(", "));
            storeSummary = storesInCart.size() + " stores: " + names;
        }
        cartSummaryLabel.setText(
                "Current Cart (" + storeSummary + "): " + totalQty
                        + (totalQty == 1 ? " item" : " items")
                        + " • Subtotal: " + FormatUtil.formatCurrency(cart.calculateTotal())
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

    static String formatStarRating(int rating) {
        int clamped = Math.max(0, Math.min(5, rating));
        return "★".repeat(clamped) + "☆".repeat(5 - clamped) + " (" + clamped + "/5)";
    }
}
