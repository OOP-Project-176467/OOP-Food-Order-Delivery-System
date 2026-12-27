package com.fooddelivery.util;

import javafx.application.Platform;
import javafx.geometry.Pos;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.DialogPane;
import javafx.scene.control.Label;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

import java.net.URL;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Optional;

/**
 * Utility class for displaying standardized alert and confirmation dialogs.
 * Uses an in-window modal overlay when the main Stage is showing to avoid OS window-manager
 * focus/minimize/unmaximize glitches (notably on Wayland/XWayland), with fallback to JavaFX Alert.
 */
public final class AlertHelper {
    private static final Deque<Object> ACTIVE_LOOPS = new ArrayDeque<>();

    private AlertHelper() {
    }

    public static void showError(String title, String message) {
        showDialog(Alert.AlertType.ERROR, title, message, false);
    }

    public static void showWarning(String title, String message) {
        showDialog(Alert.AlertType.WARNING, title, message, false);
    }

    public static void showInfo(String title, String message) {
        showDialog(Alert.AlertType.INFORMATION, title, message, false);
    }

    public static void showSuccess(String title, String message) {
        String resolvedTitle = (title == null || title.isBlank()) ? "Success" : title;
        showDialog(Alert.AlertType.INFORMATION, resolvedTitle, message, false);
    }

    public static boolean showConfirmation(String title, String message) {
        return showDialog(Alert.AlertType.CONFIRMATION, title, message, true);
    }

    static void dismissAllActiveDialogs() {
        while (!ACTIVE_LOOPS.isEmpty()) {
            Object key = ACTIVE_LOOPS.pop();
            if (Platform.isNestedLoopRunning()) {
                Platform.exitNestedEventLoop(key, Boolean.FALSE);
            }
        }
    }

    private static boolean showDialog(Alert.AlertType type, String title, String message, boolean confirmation) {
        Stage stage = SceneManager.getPrimaryStage();
        StackPane overlayLayer = SceneManager.getOverlayLayer();
        if (stage != null && stage.isShowing() && overlayLayer != null && Platform.isFxApplicationThread()) {
            return showInWindowModal(overlayLayer, type, title, message, confirmation);
        }
        return showNativeAlert(type, title, message, confirmation);
    }

    private static boolean showInWindowModal(
            StackPane overlayLayer,
            Alert.AlertType type,
            String title,
            String message,
            boolean confirmation
    ) {
        Object loopKey = new Object();

        Label badge = new Label(badgeText(type));
        badge.getStyleClass().addAll("modal-badge", badgeStyleClass(type));
        badge.setMinWidth(Region.USE_PREF_SIZE);

        Label titleLabel = new Label(title == null || title.isBlank() ? "Notice" : title);
        titleLabel.getStyleClass().add("modal-title");
        titleLabel.setWrapText(true);

        HBox header = new HBox(10.0, badge, titleLabel);
        header.setAlignment(Pos.CENTER_LEFT);

        Label messageLabel = new Label(message == null ? "" : message);
        messageLabel.getStyleClass().add("modal-message");
        messageLabel.setWrapText(true);
        messageLabel.setMaxWidth(Double.MAX_VALUE);

        Runnable[] closeHandler = new Runnable[1];
        boolean[] closed = new boolean[1];

        Button okButton = new Button(confirmation ? "Confirm" : "OK");
        okButton.getStyleClass().add(type == Alert.AlertType.ERROR ? "btn-danger" : "btn-primary");
        okButton.setDefaultButton(true);
        okButton.setMinWidth(Region.USE_PREF_SIZE);

        HBox buttonBar = new HBox(10.0);
        buttonBar.setAlignment(Pos.CENTER_RIGHT);

        if (confirmation) {
            Button cancelButton = new Button("Cancel");
            cancelButton.getStyleClass().add("btn-secondary");
            cancelButton.setCancelButton(true);
            cancelButton.setMinWidth(Region.USE_PREF_SIZE);
            cancelButton.setOnAction(e -> finishModal(loopKey, closed, closeHandler[0], false));
            buttonBar.getChildren().addAll(cancelButton, okButton);
        } else {
            okButton.setCancelButton(true);
            buttonBar.getChildren().add(okButton);
        }

        okButton.setOnAction(e -> finishModal(loopKey, closed, closeHandler[0], true));

        VBox card = new VBox(14.0, header, messageLabel, buttonBar);
        card.getStyleClass().add("modal-dialog-card");
        card.setMaxWidth(440.0);
        card.setMinWidth(280.0);
        card.setMaxHeight(Region.USE_PREF_SIZE);

        StackPane backdrop = new StackPane(card);
        backdrop.getStyleClass().add("modal-backdrop");
        backdrop.setAlignment(Pos.CENTER);
        backdrop.setOnKeyPressed(event -> {
            if (event.getCode() == KeyCode.ESCAPE) {
                finishModal(loopKey, closed, closeHandler[0], false);
                event.consume();
            } else if (event.getCode() == KeyCode.ENTER) {
                finishModal(loopKey, closed, closeHandler[0], true);
                event.consume();
            }
        });

        closeHandler[0] = () -> {
            overlayLayer.getChildren().remove(backdrop);
            if (overlayLayer.getChildren().isEmpty()) {
                overlayLayer.setVisible(false);
                overlayLayer.setManaged(false);
            }
        };

        overlayLayer.getChildren().add(backdrop);
        overlayLayer.setVisible(true);
        overlayLayer.setManaged(true);
        Platform.runLater(okButton::requestFocus);

        ACTIVE_LOOPS.push(loopKey);
        try {
            Object result = Platform.enterNestedEventLoop(loopKey);
            return Boolean.TRUE.equals(result);
        } finally {
            ACTIVE_LOOPS.remove(loopKey);
            if (!closed[0]) {
                closed[0] = true;
                closeHandler[0].run();
            }
        }
    }

    private static void finishModal(Object loopKey, boolean[] closed, Runnable cleanup, boolean confirmed) {
        if (closed[0]) {
            return;
        }
        closed[0] = true;
        if (cleanup != null) {
            cleanup.run();
        }
        ACTIVE_LOOPS.remove(loopKey);
        if (Platform.isNestedLoopRunning()) {
            Platform.exitNestedEventLoop(loopKey, confirmed);
        }
    }

    private static String badgeText(Alert.AlertType type) {
        return switch (type) {
            case ERROR -> "!";
            case WARNING -> "!";
            case CONFIRMATION -> "?";
            default -> "✓";
        };
    }

    private static String badgeStyleClass(Alert.AlertType type) {
        return switch (type) {
            case ERROR -> "modal-badge-error";
            case WARNING -> "modal-badge-warning";
            case CONFIRMATION -> "modal-badge-confirm";
            default -> "modal-badge-info";
        };
    }

    private static boolean showNativeAlert(Alert.AlertType type, String title, String message, boolean confirmation) {
        Alert alert = new Alert(type);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);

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

        Optional<ButtonType> result = alert.showAndWait();
        return !confirmation || (result.isPresent() && result.get() == ButtonType.OK);
    }
}
