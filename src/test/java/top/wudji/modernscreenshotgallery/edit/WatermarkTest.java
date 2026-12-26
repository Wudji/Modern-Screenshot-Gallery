package top.wudji.modernscreenshotgallery.edit;

import org.junit.jupiter.api.Test;
import top.wudji.modernscreenshotgallery.library.CaptureInfo;
import top.wudji.modernscreenshotgallery.library.Photo;

import java.awt.Color;
import java.awt.image.BufferedImage;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WatermarkTest {
    @Test
    void keepsTextReadableAcrossTemplatesAndAspectRatios() {
        Photo photo = new Photo(Path.of("2026-12-26_15.30.00.png"), 0, 0, CaptureInfo.EMPTY);
        for (int width : new int[]{640, 840, 480}) {
            var source = new BufferedImage(width, 360, BufferedImage.TYPE_INT_RGB);
            var g = source.createGraphics();
            g.setColor(new Color(width * 19073));
            g.fillRect(0, 0, width, 360);
            g.dispose();
            for (var mode : Palette.Mode.values()) {
                Palette colors = Palette.extract(source, mode);
                double a = Palette.luminance(colors.background()) + .05;
                double b = Palette.luminance(colors.text()) + .05;
                assertTrue(Math.max(a, b) / Math.min(a, b) >= 4.5);
            }
            for (var template : Watermark.Template.values()) {
                var mark = new Watermark(template, Palette.Mode.AMBIENT_LIGHT, Watermark.Badge.CAMERA,
                        "山间日落", "Long signature for a panoramic landscape", 3, false, false, false, false);
                var result = mark.apply(source, photo, new BufferedImage(8, 8, BufferedImage.TYPE_INT_RGB));
                assertTrue(result.getHeight() >= 360);
                assertEquals(source.getRGB(0, 0), result.getRGB(result.getWidth() / 2, 180));
            }
        }
    }
}
