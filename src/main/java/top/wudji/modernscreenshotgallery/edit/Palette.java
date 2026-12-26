package top.wudji.modernscreenshotgallery.edit;

import top.wudji.modernscreenshotgallery.library.Maths;

import java.awt.Color;
import java.awt.image.BufferedImage;

public record Palette(Color background, Color text) {
    public enum Mode {
        WHITE, BLACK, AMBIENT_LIGHT, AMBIENT_DARK, RICH, ACCENT
    }

    public static Palette extract(BufferedImage image, Mode mode) {
        int[] bins = new int[4096];
        int main = 0;
        int vivid = 0;
        double best = 0;
        for (int y = 0; y < image.getHeight(); y += Maths.ceilDiv(image.getHeight(), 72)) {
            for (int x = 0; x < image.getWidth(); x += Maths.ceilDiv(image.getWidth(), 128)) {
                int rgb = image.getRGB(x, y);
                int r = rgb >> 20 & 15;
                int g = rgb >> 12 & 15;
                int b = rgb >> 4 & 15;
                int index = r << 8 | g << 4 | b;
                int count = ++bins[index];
                if (count > bins[main]) {
                    main = index;
                }
                int range = Math.max(r, Math.max(g, b)) - Math.min(r, Math.min(g, b));
                double score = range * Math.sqrt(count);
                if (score > best) {
                    best = score;
                    vivid = index;
                }
            }
        }
        float[] hsb = Color.RGBtoHSB((main >> 8) * 17, (main >> 4 & 15) * 17, (main & 15) * 17, null);
        Color background = switch (mode) {
            case WHITE -> Color.WHITE;
            case BLACK -> Color.BLACK;
            case AMBIENT_LIGHT -> Color.getHSBColor(hsb[0], hsb[1] * .16f, .98f);
            case AMBIENT_DARK -> Color.getHSBColor(hsb[0], hsb[1] * .65f, .18f);
            case RICH -> Color.getHSBColor(hsb[0], hsb[1], Maths.clamp(hsb[2], .28f, .85f));
            case ACCENT -> best == 0 ? Color.getHSBColor(hsb[0], hsb[1], hsb[2])
                    : new Color((vivid >> 8) * 17, (vivid >> 4 & 15) * 17, (vivid & 15) * 17);
        };
        double luminance = luminance(background);
        Color text = luminance > .179 ? Color.BLACK : Color.WHITE;
        return new Palette(background, text);
    }

    static double luminance(Color color) {
        return .2126 * linear(color.getRed()) + .7152 * linear(color.getGreen()) + .0722 * linear(color.getBlue());
    }

    private static double linear(int channel) {
        double value = channel / 255.0;
        return value <= .04045 ? value / 12.92 : Math.pow((value + .055) / 1.055, 2.4);
    }
}
