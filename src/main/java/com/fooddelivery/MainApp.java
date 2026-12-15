package com.fooddelivery;

import com.fooddelivery.util.SceneManager;
import javafx.application.Application;
import javafx.stage.Stage;

/**
 * Entry point of the Food Order Delivery System JavaFX application.
 */
public class MainApp extends Application {
    public static final String APP_TITLE = "Food Order Delivery System";
    private static final double MIN_WIDTH = 900.0;
    private static final double MIN_HEIGHT = 620.0;

    @Override
    public void start(Stage primaryStage) {
        primaryStage.setMinWidth(MIN_WIDTH);
        primaryStage.setMinHeight(MIN_HEIGHT);

        SceneManager.init(primaryStage);
        SceneManager.switchScene(SceneManager.AUTH_VIEW, APP_TITLE + " - Sign In");
    }

    public static void main(String[] args) {
        launch(args);
    }
}
