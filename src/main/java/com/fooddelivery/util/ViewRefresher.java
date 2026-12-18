package com.fooddelivery.util;

import javafx.animation.Animation;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.scene.Node;
import javafx.util.Duration;

/**
 * Periodically refreshes a screen so status changes made by other roles show up without reopening it.
 * The timer stops automatically when the screen is replaced (its root node leaves the scene).
 */
public final class ViewRefresher {
    public static final Duration DEFAULT_INTERVAL = Duration.seconds(3);

    private ViewRefresher() {
    }

    public static Timeline attach(Node root, Runnable refreshAction) {
        return attach(root, refreshAction, DEFAULT_INTERVAL);
    }

    public static Timeline attach(Node root, Runnable refreshAction, Duration interval) {
        Timeline timeline = new Timeline(new KeyFrame(interval, event -> refreshAction.run()));
        timeline.setCycleCount(Animation.INDEFINITE);
        timeline.play();
        root.sceneProperty().addListener((obs, oldScene, newScene) -> {
            if (newScene == null) {
                timeline.stop();
            }
        });
        return timeline;
    }
}
