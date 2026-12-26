package top.wudji.modernscreenshotgallery.client;

import org.joml.Matrix3x2f;
import top.wudji.modernscreenshotgallery.library.Maths;

final class PreviewZoom {
    private static final long DURATION = 160_000_000L;
    private final int width;
    private final int height;
    private double fit;
    private double scale = 1;
    private double x;
    private double y;
    private double targetScale = 1;
    private double targetX;
    private double targetY;
    private long remaining;

    PreviewZoom(int width, int height) {
        this.width = width;
        this.height = height;
    }

    void open() {
        scale = .95;
        remaining = DURATION;
    }

    void resize(int availableWidth, int availableHeight) {
        fit = Math.min((double) availableWidth / width, (double) availableHeight / height);
    }

    double scale() {
        return scale;
    }

    void scroll(double mouseX, double mouseY, double steps) {
        double factor = Math.pow(1.15, steps);
        double next = targetScale * factor;
        // Accumulate wheel steps unless the old motion would keep going the wrong way.
        if ((next - scale) * steps < -1e-9) {
            next = scale * factor;
        }
        next = Maths.clamp(next, .25, 16);
        if (next == targetScale) {
            return;
        }
        boolean crossesFit = (next - 1) * (targetScale - 1) < 0;
        if (Math.abs(next - 1) < 1e-9 || (crossesFit && Math.abs(steps) <= 1)) {
            next = 1;
        }
        // Offsets are fractions of the fitted image, relative to its center.
        double ratio = next / scale;
        targetX = limit(x + (mouseX / (width * fit) - x) * (1 - ratio), next);
        targetY = limit(y + (mouseY / (height * fit) - y) * (1 - ratio), next);
        targetScale = next;
        remaining = DURATION;
    }

    void drag(double dx, double dy) {
        double shiftX = dx / (width * fit);
        double shiftY = dy / (height * fit);
        x = limit(x + shiftX, scale);
        y = limit(y + shiftY, scale);
        targetX = limit(targetX + shiftX, targetScale);
        targetY = limit(targetY + shiftY, targetScale);
    }

    private static double limit(double offset, double scale) {
        double extent = Math.max(0, (scale - 1) / 2);
        return Maths.clamp(offset, -extent, extent);
    }

    void reset() {
        targetScale = 1;
        targetX = 0;
        targetY = 0;
        remaining = DURATION;
    }

    void advance(long elapsed) {
        if (remaining == 0) {
            return;
        }
        if (elapsed >= remaining) {
            scale = targetScale;
            x = targetX;
            y = targetY;
            remaining = 0;
            return;
        }
        // One cubic easing curve keeps the anchor fixed throughout the motion.
        double fraction = 1 - (double) elapsed / remaining;
        double progress = 1 - fraction * fraction * fraction;
        scale += (targetScale - scale) * progress;
        x += (targetX - x) * progress;
        y += (targetY - y) * progress;
        remaining -= elapsed;
    }

    double translateX(double centerX) {
        return centerX + (x - scale / 2) * width * fit;
    }

    double translateY(double centerY) {
        return centerY + (y - scale / 2) * height * fit;
    }

    float drawScale() {
        return (float) (fit * scale);
    }

    void apply(Matrix3x2f pose, double centerX, double centerY) {
        pose.translate((float) translateX(centerX), (float) translateY(centerY));
        pose.scale(drawScale());
    }
}
