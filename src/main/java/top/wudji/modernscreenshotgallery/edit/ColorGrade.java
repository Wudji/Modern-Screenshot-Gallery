package top.wudji.modernscreenshotgallery.edit;

import top.wudji.modernscreenshotgallery.library.Maths;

import java.awt.image.BufferedImage;
import java.awt.image.ConvolveOp;
import java.awt.image.DataBufferInt;
import java.awt.image.Kernel;
import java.util.Arrays;

public final class ColorGrade {
    public enum Preset {
        ORIGINAL(0, 0, 0, 0, 0, 0, 0, 0, 0, 0),
        VIVID(6, 15, -10, 8, 25, 30, 2, 0, 5, 12),
        CINEMA(-5, 24, -24, 12, -18, 8, -10, -5, 38, 12),
        FILM(3, -12, -24, 22, -16, 6, 16, 7, 22, 0),
        GOLDEN(8, 12, -16, 9, 14, 18, 42, 4, 20, 0),
        FROST(8, 4, -10, 14, -14, 18, -45, -6, 10, 5),
        NOIR(0, 46, 5, -8, -100, 0, 0, 0, 35, 25);

        private final int[] settings;

        Preset(int... settings) {
            this.settings = settings;
        }

        public int[] valuesCopy() {
            return settings.clone();
        }
    }

    private ColorGrade() {
    }

    // Always produce an independent raster so subsequent edits cannot touch the source.
    public static BufferedImage apply(BufferedImage source, int[] adjustments) {
        int width = source.getWidth();
        int height = source.getHeight();
        BufferedImage result = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        int[] pixels = ((DataBufferInt) result.getRaster().getDataBuffer()).getData();
        source.getRGB(0, 0, width, height, pixels, 0, width);
        if (Arrays.equals(adjustments, Preset.ORIGINAL.settings)) {
            return result;
        }
        float exposure = (float) Math.pow(2, adjustments[0] / 50.0);
        float contrast = 1 + adjustments[1] / 100f;
        float[] tone = new float[256];
        for (int i = 0; i < tone.length; i++) {
            float light = i / 255f;
            tone[i] = (i * exposure - 128) * contrast + 128 - i
                    + adjustments[2] * light * light + adjustments[3] * (1 - light) * (1 - light);
        }
        for (int y = 0; y < height; y++) {
            float dy = (2f * y + 1) / height - 1;
            for (int x = 0; x < width; x++) {
                int index = y * width + x;
                int pixel = pixels[index];
                int red = pixel >> 16 & 255;
                int green = pixel >> 8 & 255;
                int blue = pixel & 255;
                int luma = (54 * red + 183 * green + 19 * blue) >> 8;
                int span = Math.max(red, Math.max(green, blue)) - Math.min(red, Math.min(green, blue));
                float saturation = (1 + adjustments[4] / 100f + adjustments[5] / 100f * (1 - span / 255f))
                        * exposure * contrast;
                float dx = (2f * x + 1) / width - 1;
                float edge = 1 - (dx * dx + dy * dy) * adjustments[8] / 200f;
                float base = luma + tone[luma];
                int r = channel((base + (red - luma) * saturation + adjustments[6] * .55f + adjustments[7] * .2f) * edge);
                int g = channel((base + (green - luma) * saturation - adjustments[7] * .5f) * edge);
                int b = channel((base + (blue - luma) * saturation - adjustments[6] * .55f + adjustments[7] * .2f) * edge);
                pixels[index] = pixel & 0xff000000 | r << 16 | g << 8 | b;
            }
        }
        if (adjustments[9] == 0 || width < 3 || height < 3) {
            return result;
        }
        float amount = adjustments[9] / 200f;
        float[] kernel = {0, -amount, 0, -amount, 1 + 4 * amount, -amount, 0, -amount, 0};
        return new ConvolveOp(new Kernel(3, 3, kernel), ConvolveOp.EDGE_NO_OP, null).filter(result, null);
    }

    private static int channel(float value) {
        return Maths.clamp(Math.round(value), 0, 255);
    }
}
