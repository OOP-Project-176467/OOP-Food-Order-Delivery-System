package com.fooddelivery.util;

import javafx.beans.value.ChangeListener;
import javafx.geometry.Orientation;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.SplitPane;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.layout.Region;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Dynamically adapts JavaFX layouts to window size changes across compact, medium, and wide breakpoints.
 */
public final class ResponsiveManager {
    public static final double MIN_WINDOW_WIDTH = 640.0;
    public static final double MIN_WINDOW_HEIGHT = 500.0;

    public static final double COMPACT_MAX_WIDTH = 820.0;
    public static final double WIDE_MIN_WIDTH = 1240.0;

    public static final String CLASS_COMPACT = "layout-compact";
    public static final String CLASS_MEDIUM = "layout-medium";
    public static final String CLASS_WIDE = "layout-wide";

    public static final String STYLE_RESPONSIVE_SPLIT = "responsive-split";
    public static final String STYLE_HIDE_COMPACT = "responsive-hide-compact";
    public static final String STYLE_BRAND_PANEL = "brand-panel";

    private static final double DEFAULT_HORIZONTAL_DIVIDER = 0.62;
    private static final double DEFAULT_VERTICAL_DIVIDER = 0.55;
    private static final String LISTENER_KEY = ResponsiveManager.class.getName() + ".widthListener";

    public enum Breakpoint {
        COMPACT(CLASS_COMPACT),
        MEDIUM(CLASS_MEDIUM),
        WIDE(CLASS_WIDE);

        private final String styleClass;

        Breakpoint(String styleClass) {
            this.styleClass = styleClass;
        }

        public String getStyleClass() {
            return this.styleClass;
        }

        public static Breakpoint fromWidth(double width) {
            if (Double.isNaN(width) || width <= 0) {
                return MEDIUM;
            }
            if (width < COMPACT_MAX_WIDTH) {
                return COMPACT;
            }
            if (width >= WIDE_MIN_WIDTH) {
                return WIDE;
            }
            return MEDIUM;
        }
    }

    private ResponsiveManager() {
    }

    /**
     * Computes a comfortable initial window size based on the primary screen's visual bounds.
     */
    public static double[] computeInitialWindowSize(double screenWidth, double screenHeight) {
        if (screenWidth <= 0 || screenHeight <= 0 || Double.isNaN(screenWidth) || Double.isNaN(screenHeight)) {
            return new double[]{1024.0, 680.0};
        }
        double maxUsableWidth = Math.max(MIN_WINDOW_WIDTH, screenWidth - 40.0);
        double maxUsableHeight = Math.max(MIN_WINDOW_HEIGHT, screenHeight - 40.0);

        double targetWidth = clamp(screenWidth * 0.80, 960.0, 1280.0);
        double targetHeight = clamp(screenHeight * 0.82, 660.0, 820.0);

        return new double[]{
                Math.min(targetWidth, maxUsableWidth),
                Math.min(targetHeight, maxUsableHeight)
        };
    }

    /**
     * Computes proportional width for the auth branding panel on medium and wide windows.
     */
    public static double computeBrandPanelWidth(double windowWidth) {
        return clamp(windowWidth * 0.36, 260.0, 420.0);
    }

    /**
     * Parses a preferred horizontal divider position from a SplitPane's userData, falling back to default.
     */
    public static double parseDividerPosition(Object userData, double fallback) {
        if (userData == null) {
            return fallback;
        }
        try {
            double parsed = Double.parseDouble(userData.toString().trim());
            if (parsed > 0.1 && parsed < 0.9) {
                return parsed;
            }
        } catch (NumberFormatException ignored) {
            // Fall back to default divider ratio.
        }
        return fallback;
    }

    /**
     * Binds responsive layout adjustments to the given scene and root node,
     * replacing any listener previously attached to the scene.
     */
    @SuppressWarnings("unchecked")
    public static void bind(Scene scene, Parent root) {
        if (scene == null || root == null) {
            return;
        }

        Object existing = scene.getProperties().remove(LISTENER_KEY);
        if (existing instanceof ChangeListener<?> oldListener) {
            scene.widthProperty().removeListener((ChangeListener<Number>) oldListener);
        }

        List<SplitPane> responsiveSplits = new ArrayList<>();
        List<Node> compactHiddenNodes = new ArrayList<>();
        List<Region> brandPanels = new ArrayList<>();
        traverse(root, node -> {
            if (node instanceof SplitPane splitPane && node.getStyleClass().contains(STYLE_RESPONSIVE_SPLIT)) {
                responsiveSplits.add(splitPane);
            }
            if (node.getStyleClass().contains(STYLE_HIDE_COMPACT)) {
                compactHiddenNodes.add(node);
            }
            if (node instanceof Region region && node.getStyleClass().contains(STYLE_BRAND_PANEL)) {
                brandPanels.add(region);
            }
        });

        Breakpoint[] lastBreakpoint = new Breakpoint[1];
        double[] lastBrandWidth = new double[]{-1.0};

        ChangeListener<Number> widthListener = (obs, oldVal, newVal) -> {
            double width = newVal == null ? 0.0 : newVal.doubleValue();
            applyResponsiveState(
                    root, width, responsiveSplits, compactHiddenNodes, brandPanels, lastBreakpoint, lastBrandWidth
            );
        };

        scene.getProperties().put(LISTENER_KEY, widthListener);
        scene.widthProperty().addListener(widthListener);

        double initialWidth = scene.getWidth() > 0
                ? scene.getWidth()
                : (root.prefWidth(-1) > 0 ? root.prefWidth(-1) : 1024.0);
        applyResponsiveState(
                root, initialWidth, responsiveSplits, compactHiddenNodes, brandPanels, lastBreakpoint, lastBrandWidth
        );
    }

    private static void applyResponsiveState(
            Parent root,
            double width,
            List<SplitPane> responsiveSplits,
            List<Node> compactHiddenNodes,
            List<Region> brandPanels,
            Breakpoint[] lastBreakpoint,
            double[] lastBrandWidth
    ) {
        Breakpoint breakpoint = Breakpoint.fromWidth(width);
        boolean isCompact = breakpoint == Breakpoint.COMPACT;

        if (lastBreakpoint[0] != breakpoint) {
            lastBreakpoint[0] = breakpoint;
            root.getStyleClass().removeAll(CLASS_COMPACT, CLASS_MEDIUM, CLASS_WIDE);
            root.getStyleClass().add(breakpoint.getStyleClass());

            for (Node node : compactHiddenNodes) {
                node.setVisible(!isCompact);
                node.setManaged(!isCompact);
            }

            Orientation targetOrientation = isCompact ? Orientation.VERTICAL : Orientation.HORIZONTAL;
            for (SplitPane splitPane : responsiveSplits) {
                if (splitPane.getOrientation() != targetOrientation) {
                    splitPane.setOrientation(targetOrientation);
                    double divider = isCompact
                            ? DEFAULT_VERTICAL_DIVIDER
                            : parseDividerPosition(splitPane.getUserData(), DEFAULT_HORIZONTAL_DIVIDER);
                    splitPane.setDividerPositions(divider);
                }
            }
        }

        if (!isCompact && !brandPanels.isEmpty()) {
            double brandWidth = Math.round(computeBrandPanelWidth(width));
            if (Math.abs(brandWidth - lastBrandWidth[0]) >= 1.0) {
                lastBrandWidth[0] = brandWidth;
                for (Region panel : brandPanels) {
                    panel.setPrefWidth(brandWidth);
                }
            }
        }
    }

    /**
     * Traverses all nodes reachable from {@code root}, including inactive {@link TabPane} tabs,
     * {@link ScrollPane} contents, and {@link SplitPane} items before skin creation.
     */
    static void traverse(Node node, Consumer<Node> visitor) {
        if (node == null) {
            return;
        }
        visitor.accept(node);
        if (node instanceof TabPane tabPane) {
            for (Tab tab : tabPane.getTabs()) {
                traverse(tab.getContent(), visitor);
            }
        } else if (node instanceof ScrollPane scrollPane) {
            traverse(scrollPane.getContent(), visitor);
        } else if (node instanceof SplitPane splitPane) {
            for (Node item : splitPane.getItems()) {
                traverse(item, visitor);
            }
        } else if (node instanceof Parent parent) {
            for (Node child : parent.getChildrenUnmodifiable()) {
                traverse(child, visitor);
            }
        }
    }

    private static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }
}
