package com.fooddelivery.util;

import javafx.scene.control.Alert;
import javafx.scene.control.ButtonType;
import javafx.scene.control.DialogPane;
import javafx.scene.layout.Region;
import javafx.stage.Stage;

import java.net.URL;
import java.util.Optional;

/**
 * Utility class for displaying standardized JavaFX alert and confirmation dialogs.
 */
public final class AlertHelper {

    private AlertHelper() {
    }

    public static void showError(String title, String message) {
        Alert alert = createAlert(Alert.AlertType.ERROR, title, message);
        alert.showAndWait();
    }

    public static void showWarning(String title, String message) {
        Alert alert = createAlert(Alert.AlertType.WARNING, title, message);
        alert.showAndWait();
    }

    public static void showInfo(String title, String message) {
        Alert alert = createAlert(Alert.AlertType.INFORMATION, title, message);
        alert.showAndWait();
    }

    public static void showSuccess(String title, String message) {
        String resolvedTitle = (title == null || title.isBlank()) ? "Success" : title;
        Alert alert = createAlert(Alert.AlertType.INFORMATION, resolvedTitle, message);
        alert.showAndWait();
    }

    public static boolean showConfirmation(String title, String message) {
        Alert alert = createAlert(Alert.AlertType.CONFIRMATION, title, message);
        Optional<ButtonType> result = alert.showAndWait();
        return result.isPresent() && result.get() == ButtonType.OK;
    }

    private static Alert createAlert(Alert.AlertType type, String title, String message) {
        Alert alert = new Alert(type);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);

        Stage owner = SceneManager.getPrimaryStage();
        if (owner != null && owner.isShowing()) {
            alert.initOwner(owner);
        }

        DialogPane dialogPane = alert.getDialogPane();
        dialogPane.getStyleClass().add("app-dialog");
        dialogPane.setMinHeight(Region.USE_PREF_SIZE);

        URL cssUrl = AlertHelper.class.getResource(SceneManager.STYLESHEET_PATH);
        if (cssUrl != null) {
            String cssExternalForm = cssUrl.toExternalForm();
            if (!dialogPane.getStylesheets().contains(cssExternalForm)) {
                dialogPane.getStylesheets().add(cssExternalForm);
            }
        }

        return alert;
    }
}

