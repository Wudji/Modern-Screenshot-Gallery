package top.wudji.modernscreenshotgallery.edit;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.TexturePaint;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.awt.image.ConvolveOp;
import java.awt.image.Kernel;

final class GlassFrame {
    private static final int RADIUS = 24;
    private static final float[] WEIGHTS = gaussian();

    private GlassFrame() {
    }

    static Palette draw(BufferedImage target, BufferedImage image, int padding, Palette.Mode mode) {
        int width = image.getWidth();
        int height = image.getHeight();
        int w = target.getWidth();
        int h = target.getHeight();
        // Sample the landscape, excluding the hotbar, hand and screen edges.
        BufferedImage scene = image.getSubimage(width / 8, height / 10,
                Math.max(1, width * 3 / 4), Math.max(1, height * 3 / 5));
        Palette palette = Palette.extract(scene, mode);
        BufferedImage blur = blur(scene);
        var g = target.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.drawImage(blur, 0, 0, w, h, null);
        g.setColor(veil(palette));
        g.fillRect(0, 0, w, h);

        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        float arc = padding * .58f;
        var frame = new RoundRectangle2D.Float(padding, padding, width, height, arc, arc);
        var shadow = new RoundRectangle2D.Float(padding, padding * 1.10f, width, height, arc, arc);
        for (int i = 1; i <= 18; i++) {
            float spread = i / 18f;
            int alpha = Math.round(6 * (1 - spread) * (1 - spread));
            g.setColor(new Color(8, 16, 30, alpha));
            g.setStroke(new BasicStroke(padding * spread));
            g.draw(shadow);
        }
        g.setColor(new Color(255, 255, 255, 80));
        g.setStroke(new BasicStroke(Math.max(1, padding / 32f)));
        g.draw(frame);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        g.setPaint(new TexturePaint(image, new Rectangle(padding, padding, width, height)));
        g.fill(frame);
        g.dispose();
        return palette;
    }

    private static BufferedImage blur(BufferedImage scene) {
        // Fixed work for the Gaussian passes, independent of export resolution.
        var sample = new BufferedImage(64 + 2 * RADIUS, 40 + 2 * RADIUS, BufferedImage.TYPE_INT_RGB);
        var g = sample.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.drawImage(scene, 0, 0, sample.getWidth(), sample.getHeight(), null);
        g.dispose();
        var horizontal = new ConvolveOp(new Kernel(WEIGHTS.length, 1, WEIGHTS));
        var vertical = new ConvolveOp(new Kernel(1, WEIGHTS.length, WEIGHTS));
        var blurred = vertical.filter(horizontal.filter(sample, null), null);
        // Discard the filter's empty border before scaling the backdrop.
        return blurred.getSubimage(RADIUS, RADIUS, 64, 40);
    }

    private static float[] gaussian() {
        float[] kernel = new float[2 * RADIUS + 1];
        float total = 0;
        double sigma = RADIUS / 2.3;
        for (int i = -RADIUS; i <= RADIUS; i++) {
            float weight = (float) Math.exp(-i * i / (2 * sigma * sigma));
            kernel[i + RADIUS] = weight;
            total += weight;
        }
        for (int i = 0; i < kernel.length; i++) {
            kernel[i] /= total;
        }
        return kernel;
    }

    private static Color veil(Palette palette) {
        Color tint = palette.background();
        boolean lightText = palette.text().equals(Color.WHITE);
        int alpha = lightText ? 148 : 156;
        while (alpha < 255) {
            int base = lightText ? 255 - alpha : 0;
            Color worstCase = new Color(base + tint.getRed() * alpha / 255, base + tint.getGreen() * alpha / 255,
                    base + tint.getBlue() * alpha / 255);
            double light = Palette.luminance(worstCase) + .05;
            if ((lightText ? 1.05 / light : light / .05) >= 4.5) {
                break;
            }
            alpha = Math.min(255, alpha + 4);
        }
        return new Color(tint.getRGB() & 0xffffff | alpha << 24, true);
    }
}
