package top.wudji.modernscreenshotgallery.client;

import org.joml.Matrix3x2f;
import org.joml.Vector2f;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PreviewZoomTest {
    private final PreviewZoom view = new PreviewZoom(1920, 1080);

    private Matrix3x2f transform() {
        var pose = new Matrix3x2f();
        view.apply(pose, 426.5, 200.5);
        return pose;
    }

    private void zoomAt(float x, float y, double steps, int frames) {
        var point = transform().invert().transformPosition(x, y, new Vector2f());
        view.scroll(x - 426.5, y - 200.5, steps);
        for (int frame = 0; frame < frames; frame++) {
            view.advance(8_333_333);
            var pose = transform();
            var location = pose.transformPosition(point, new Vector2f());
            assertEquals(x, location.x, .001);
            assertEquals(y, location.y, .001);
            assertEquals(pose.m00(), pose.m11());
        }
    }

    @Test
    void keepsTheVisiblePixelAnchoredWhenThePointerMovesMidZoom() {
        view.resize(853, 401);
        view.open();
        zoomAt(520.25f, 145.5f, 2, 4);
        zoomAt(672.25f, 88.5f, 6, 80);
        zoomAt(672.25f, 88.5f, -1, 80);
    }

    @Test
    void reversesImmediatelyAndRecentersAfterZoomingOutElsewhere() {
        view.resize(853, 401);
        view.scroll(245, -112, 6);
        view.advance(25_000_000);
        double peak = view.scale();
        view.scroll(-246, 74, -1);
        view.advance(8_333_333);
        assertTrue(view.scale() < peak);
        view.scroll(-246, 74, -20);
        view.advance(500_000_000);
        assertEquals(.25, view.scale());
        assertCentered();
    }

    @Test
    void returnsToFitAfterChangingTheAnchorAndDragging() {
        view.resize(853, 401);
        view.scroll(245, -112, 6);
        view.advance(500_000_000);
        view.drag(65, -35);
        view.scroll(-246, 74, -6);
        view.advance(500_000_000);
        assertEquals(1, view.scale(), .000001);
        assertCentered();
    }

    @Test
    void oppositeStepsInTheSameFrameCancelEachOther() {
        view.resize(853, 401);
        view.scroll(100, -90, 1);
        view.scroll(100, -90, -1);
        view.advance(500_000_000);
        assertEquals(1, view.scale());
        assertCentered();
    }

    @Test
    void canInterruptResetWithoutDroppingToTheResetTarget() {
        view.resize(853, 401);
        view.scroll(-100, 60, 10);
        view.advance(500_000_000);
        view.reset();
        view.advance(25_000_000);
        double before = view.scale();
        view.scroll(100, -90, 1);
        view.advance(10_000_000);
        assertTrue(view.scale() > before);
    }

    private void assertCentered() {
        var center = transform().transformPosition(960, 540, new Vector2f());
        assertEquals(426.5, center.x, .001);
        assertEquals(200.5, center.y, .001);
    }
}
