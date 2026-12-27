package com.fooddelivery.util;

import javafx.scene.layout.VBox;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ResponsiveManagerTest {

    @Test
    void testBreakpointFromWidth_CompactMediumWide_ShouldClassifyCorrectly() {
        assertEquals(ResponsiveManager.Breakpoint.COMPACT, ResponsiveManager.Breakpoint.fromWidth(640));
        assertEquals(ResponsiveManager.Breakpoint.COMPACT, ResponsiveManager.Breakpoint.fromWidth(819.9));
        assertEquals(ResponsiveManager.Breakpoint.MEDIUM, ResponsiveManager.Breakpoint.fromWidth(820));
        assertEquals(ResponsiveManager.Breakpoint.MEDIUM, ResponsiveManager.Breakpoint.fromWidth(1024));
        assertEquals(ResponsiveManager.Breakpoint.MEDIUM, ResponsiveManager.Breakpoint.fromWidth(1239.9));
        assertEquals(ResponsiveManager.Breakpoint.WIDE, ResponsiveManager.Breakpoint.fromWidth(1240));
        assertEquals(ResponsiveManager.Breakpoint.WIDE, ResponsiveManager.Breakpoint.fromWidth(1920));
    }

    @Test
    void testBreakpointFromWidth_InvalidWidth_ShouldDefaultToMedium() {
        assertEquals(ResponsiveManager.Breakpoint.MEDIUM, ResponsiveManager.Breakpoint.fromWidth(0));
        assertEquals(ResponsiveManager.Breakpoint.MEDIUM, ResponsiveManager.Breakpoint.fromWidth(-100));
        assertEquals(ResponsiveManager.Breakpoint.MEDIUM, ResponsiveManager.Breakpoint.fromWidth(Double.NaN));
    }

    @Test
    void testComputeInitialWindowSize_StandardAndLargeScreens_ShouldStayWithinComfortableBounds() {
        double[] fhd = ResponsiveManager.computeInitialWindowSize(1920, 1080);
        assertEquals(1280.0, fhd[0], 0.01);
        assertEquals(820.0, fhd[1], 0.01);

        double[] laptop = ResponsiveManager.computeInitialWindowSize(1366, 768);
        assertTrue(laptop[0] >= 960.0 && laptop[0] <= 1326.0);
        assertTrue(laptop[1] >= 660.0 && laptop[1] <= 728.0);
    }

    @Test
    void testComputeInitialWindowSize_SmallScreen_ShouldFitInsideVisualBounds() {
        double[] small = ResponsiveManager.computeInitialWindowSize(800, 600);
        assertEquals(760.0, small[0], 0.01);
        assertEquals(560.0, small[1], 0.01);
    }

    @Test
    void testComputeBrandPanelWidth_ShouldScaleAndClamp() {
        assertEquals(260.0, ResponsiveManager.computeBrandPanelWidth(650), 0.01);
        assertEquals(360.0, ResponsiveManager.computeBrandPanelWidth(1000), 0.01);
        assertEquals(420.0, ResponsiveManager.computeBrandPanelWidth(1600), 0.01);
    }

    @Test
    void testParseDividerPosition_ValidAndInvalidInputs_ShouldReturnExpectedRatio() {
        assertEquals(0.35, ResponsiveManager.parseDividerPosition("0.35", 0.62), 0.001);
        assertEquals(0.62, ResponsiveManager.parseDividerPosition("invalid", 0.62), 0.001);
        assertEquals(0.62, ResponsiveManager.parseDividerPosition("0.95", 0.62), 0.001);
        assertEquals(0.62, ResponsiveManager.parseDividerPosition(null, 0.62), 0.001);
    }

    @Test
    void testTraverse_NestedContainers_ShouldVisitAllNodes() {
        VBox child = new VBox();
        VBox root = new VBox(child);
        List<Object> visited = new ArrayList<>();

        ResponsiveManager.traverse(root, visited::add);

        assertEquals(2, visited.size());
        assertSame(root, visited.get(0));
        assertSame(child, visited.get(1));
    }
}
