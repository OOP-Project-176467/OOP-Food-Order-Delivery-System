package com.fooddelivery;

import com.fooddelivery.util.ResponsiveManager;
import com.fooddelivery.util.SceneManager;
import javafx.application.Application;
import javafx.stage.Stage;

/**
 * Entry point of the Food Order Delivery System JavaFX application.
 */
public class MainApp extends Application {
    public static final String APP_TITLE = "Food Order Delivery System";

    @Override
    public void start(Stage primaryStage) {
        primaryStage.setMinWidth(ResponsiveManager.MIN_WINDOW_WIDTH);
        primaryStage.setMinHeight(ResponsiveManager.MIN_WINDOW_HEIGHT);
        primaryStage.setResizable(true);

        SceneManager.init(primaryStage);
        SceneManager.switchScene(SceneManager.AUTH_VIEW, APP_TITLE + " - Sign In");
    }

    public static void main(String[] args) {
        launch(args);
    }
}
