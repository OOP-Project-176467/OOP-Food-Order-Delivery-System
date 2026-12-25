package com.fooddelivery.util;

import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.layout.Region;

import java.util.Locale;

/**
 * Renders an order or account status as a coloured badge (see the .status-* classes in style.css).
 */
public final class StatusBadge {
    private StatusBadge() {
    }

    public static void apply(Label label, Enum<?> status) {
        apply(label, status == null ? null : status.name());
    }

    public static void apply(Label label, String status) {
        label.setText(FormatUtil.formatStatus(status));
        label.getStyleClass().removeIf(styleClass -> styleClass.startsWith("status-") && !"status-badge".equals(styleClass));
        if (!label.getStyleClass().contains("status-badge")) {
            label.getStyleClass().add("status-badge");
        }
        if (status != null) {
            label.getStyleClass().add("status-" + status.toLowerCase(Locale.ROOT));
        }
    }

    /** Table cell showing its String value as a status badge. */
    public static class Cell<S> extends TableCell<S, String> {
        private final Label badge = new Label();

        public Cell() {
            badge.setMinWidth(Region.USE_PREF_SIZE);
        }

        @Override
        protected void updateItem(String status, boolean empty) {
            super.updateItem(status, empty);
            setText(null);
            if (empty || status == null) {
                setGraphic(null);
                return;
            }
            apply(badge, status);
            setGraphic(badge);
        }
    }
}
