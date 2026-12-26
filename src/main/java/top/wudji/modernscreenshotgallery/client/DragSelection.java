package top.wudji.modernscreenshotgallery.client;

import top.wudji.modernscreenshotgallery.library.Maths;
import top.wudji.modernscreenshotgallery.library.Photo;

import java.util.BitSet;
import java.util.List;
import java.util.Set;

final class DragSelection {
    private final List<Photo> photos;
    private final Set<Photo> selected;
    private final int anchor;
    private final boolean adding;
    private final BitSet changed = new BitSet();
    private int end;
    private double scrollRemainder;

    DragSelection(List<Photo> photos, Set<Photo> selected, int anchor) {
        this.photos = photos;
        this.selected = selected;
        this.anchor = anchor;
        end = anchor;
        adding = !selected.contains(photos.get(anchor));
        setSelected(anchor, adding);
    }

    boolean extendTo(int index) {
        index = Maths.clamp(index, 0, photos.size() - 1);
        int step = Integer.compare(index, end);
        while (end != index) {
            int next = end + step;
            if (Math.abs(next - anchor) > Math.abs(end - anchor)) {
                changed.set(next, setSelected(next, adding));
            } else if (changed.get(end)) {
                // Restore only the items this drag changed when the pointer doubles back.
                changed.clear(end);
                setSelected(end, !adding);
            }
            end = next;
        }
        return step != 0;
    }

    private boolean setSelected(int index, boolean value) {
        Photo photo = photos.get(index);
        return value ? selected.add(photo) : selected.remove(photo);
    }

    int scrollStep(int y, int viewportHeight, long elapsedNanos) {
        int edge = Math.min(24, viewportHeight / 4);
        if (edge <= 0 || elapsedNanos <= 0) {
            scrollRemainder = 0;
            return 0;
        }
        int distance = Maths.clamp(y, 0, viewportHeight) - Maths.clamp(y, edge, viewportHeight - edge);
        if (distance == 0) {
            scrollRemainder = 0;
            return 0;
        }
        if (distance * scrollRemainder < 0) {
            scrollRemainder = 0;
        }
        double speed = Maths.clamp(viewportHeight, 180, 540) * (double) distance / edge;
        scrollRemainder += speed * Math.min(elapsedNanos, 50_000_000L) / 1_000_000_000;
        int pixels = (int) scrollRemainder;
        scrollRemainder -= pixels;
        return pixels;
    }
}
