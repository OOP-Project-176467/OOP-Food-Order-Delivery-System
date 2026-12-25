package com.fooddelivery.util;

import javafx.fxml.FXMLLoader;
import javafx.geometry.Rectangle2D;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Screen;
import javafx.stage.Stage;

import java.io.IOException;
import java.net.URL;
import java.util.Objects;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Centralized utility for loading FXML views and switching scenes on the primary Stage.
 */
public final class SceneManager {
    private static final Logger LOGGER = Logger.getLogger(SceneManager.class.getName());

    public static final String VIEW_PATH_PREFIX = "/com/fooddelivery/view/";
    public static final String STYLESHEET_PATH = "/com/fooddelivery/css/style.css";

    public static final String AUTH_VIEW = "AuthView.fxml";
    public static final String CUSTOMER_MAIN_VIEW = "CustomerMainView.fxml";
    public static final String CART_CHECKOUT_VIEW = "CartCheckoutView.fxml";
    public static final String ORDER_TRACKING_VIEW = "OrderTrackingView.fxml";
    public static final String STAFF_VIEW = "StaffView.fxml";
    public static final String DRIVER_VIEW = "DriverView.fxml";
    public static final String ADMIN_VIEW = "AdminView.fxml";

    private static Stage primaryStage;

    private SceneManager() {
    }

    public static void init(Stage stage) {
        primaryStage = Objects.requireNonNull(stage, "Primary stage must not be null");
    }

    public static Stage getPrimaryStage() {
        return primaryStage;
    }

    public static <T> T switchScene(String fxmlFileName) {
        return switchScene(fxmlFileName, null);
    }

    public static <T> T switchScene(String fxmlFileName, String title) {
        if (primaryStage == null) {
            throw new IllegalStateException("SceneManager has not been initialized. Call SceneManager.init(stage) first.");
        }

        String resourcePath = fxmlFileName.startsWith("/") ? fxmlFileName : VIEW_PATH_PREFIX + fxmlFileName;
        URL fxmlUrl = SceneManager.class.getResource(resourcePath);
        if (fxmlUrl == null) {
            String errorMessage = "Cannot find FXML view resource: " + resourcePath;
            LOGGER.log(Level.SEVERE, errorMessage);
            AlertHelper.showError("View Load Error", errorMessage);
            throw new IllegalStateException(errorMessage);
        }

        try {
            FXMLLoader loader = new FXMLLoader(fxmlUrl);
            Parent root = loader.load();

            Scene scene = primaryStage.getScene();
            if (scene == null) {
                Rectangle2D bounds = Screen.getPrimary().getVisualBounds();
                double[] initialSize = ResponsiveManager.computeInitialWindowSize(bounds.getWidth(), bounds.getHeight());
                scene = new Scene(root, initialSize[0], initialSize[1]);
                primaryStage.setScene(scene);
            } else {
                scene.setRoot(root);
            }

            attachStylesheet(scene);
            ResponsiveManager.bind(scene, root);

            if (title != null && !title.isBlank()) {
                primaryStage.setTitle(title);
            }

            if (!primaryStage.isShowing()) {
                primaryStage.centerOnScreen();
                primaryStage.show();
            }

            return loader.getController();
        } catch (IOException e) {
            LOGGER.log(Level.SEVERE, "Failed to load FXML view: " + resourcePath, e);
            AlertHelper.showError("Navigation Error", "Unable to load screen: " + fxmlFileName);
            return null;
        }
    }

    private static void attachStylesheet(Scene scene) {
        URL cssUrl = SceneManager.class.getResource(STYLESHEET_PATH);
        if (cssUrl != null) {
            String cssExternalForm = cssUrl.toExternalForm();
            if (!scene.getStylesheets().contains(cssExternalForm)) {
                scene.getStylesheets().add(cssExternalForm);
            }
        }
    }
}

