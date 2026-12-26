package top.wudji.modernscreenshotgallery.client;

import org.junit.jupiter.api.Test;
import top.wudji.modernscreenshotgallery.library.CaptureInfo;
import top.wudji.modernscreenshotgallery.library.Photo;

import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DragSelectionTest {
    private static List<Photo> photos(int count) {
        return IntStream.range(0, count)
                .mapToObj(i -> new Photo(Path.of("p" + i + ".png"), i, 1, CaptureInfo.EMPTY))
                .toList();
    }

    private static Set<Photo> pick(List<Photo> photos, int... indices) {
        Set<Photo> result = new HashSet<>();
        for (int index : indices) {
            result.add(photos.get(index));
        }
        return result;
    }

    @Test
    void selectsContinuouslyFromUnselectedAnchorAndRestoresWhenDoublingBack() {
        var photos = photos(6);
        var selected = pick(photos, 2);
        var drag = new DragSelection(photos, selected, 1);
        assertEquals(pick(photos, 1, 2), selected);
        assertTrue(drag.extendTo(4));
        assertEquals(pick(photos, 1, 2, 3, 4), selected);
        assertFalse(drag.extendTo(4));
        assertTrue(drag.extendTo(1));
        assertEquals(pick(photos, 1, 2), selected);
    }

    @Test
    void deselectsContinuouslyFromSelectedAnchorAndRestoresWhenDoublingBack() {
        var photos = photos(6);
        var selected = pick(photos, 1, 3);
        var drag = new DragSelection(photos, selected, 1);
        assertEquals(pick(photos, 3), selected);
        assertTrue(drag.extendTo(4));
        assertEquals(Set.of(), selected);
        assertTrue(drag.extendTo(1));
        assertEquals(pick(photos, 3), selected);
    }

    @Test
    void crossingPastAnchorRestoresFirstSideAndAppliesToOppositeSide() {
        var photos = photos(5);
        var selected = new HashSet<Photo>();
        var drag = new DragSelection(photos, selected, 2);
        drag.extendTo(4);
        assertEquals(pick(photos, 2, 3, 4), selected);
        drag.extendTo(0);
        assertEquals(pick(photos, 0, 1, 2), selected);
        drag.extendTo(2);
        assertEquals(pick(photos, 2), selected);

        var mixed = pick(photos, 0, 4);
        var second = new DragSelection(photos, mixed, 2);
        second.extendTo(4);
        assertEquals(pick(photos, 0, 2, 3, 4), mixed);
        second.extendTo(0);
        assertEquals(pick(photos, 0, 1, 2, 4), mixed);
        second.extendTo(2);
        assertEquals(pick(photos, 0, 2, 4), mixed);
    }

    @Test
    void clampsOutOfRangeIndices() {
        var photos = photos(4);
        var selected = new HashSet<Photo>();
        var drag = new DragSelection(photos, selected, 2);
        assertTrue(drag.extendTo(-5));
        assertEquals(pick(photos, 0, 1, 2), selected);
        assertTrue(drag.extendTo(99));
        assertEquals(pick(photos, 2, 3), selected);
        assertFalse(drag.extendTo(100));
    }

    @Test
    void scrollStepAutoScrollsAtEdgesAndHandlesBoundaryConditions() {
        var photos = photos(2);
        var drag = new DragSelection(photos, new HashSet<>(), 0);

        assertEquals(0, drag.scrollStep(100, 200, 20_000_000L));
        assertEquals(0, drag.scrollStep(10, 0, 20_000_000L));
        assertEquals(0, drag.scrollStep(10, 3, 20_000_000L));
        assertEquals(0, drag.scrollStep(10, -20, 20_000_000L));
        assertEquals(0, drag.scrollStep(10, 200, 0));
        assertEquals(0, drag.scrollStep(10, 200, -10_000_000L));

        int nearTop = drag.scrollStep(6, 200, 50_000_000L);
        int aboveTop = drag.scrollStep(-20, 200, 50_000_000L);
        assertTrue(nearTop < 0);
        assertTrue(aboveTop < nearTop);

        int nearBottom = drag.scrollStep(194, 200, 50_000_000L);
        int belowBottom = drag.scrollStep(220, 200, 50_000_000L);
        assertTrue(nearBottom > 0);
        assertTrue(belowBottom > nearBottom);

        assertEquals(0, drag.scrollStep(100, 200, 16_000_000L));
        int smallSum = 0;
        for (int i = 0; i < 10; i++) {
            smallSum += drag.scrollStep(195, 200, 5_000_000L);
        }
        assertTrue(smallSum > 0);

        int capped = drag.scrollStep(220, 200, 5_000_000_000L);
        assertEquals(10, capped);

        assertEquals(0, drag.scrollStep(100, 200, 16_000_000L));
        drag.scrollStep(199, 200, 4_000_000L);
        assertTrue(drag.scrollStep(0, 200, 50_000_000L) < 0);
    }
}
