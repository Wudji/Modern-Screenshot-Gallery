package top.wudji.modernscreenshotgallery.edit;

import org.junit.jupiter.api.Test;
import top.wudji.modernscreenshotgallery.library.CaptureInfo;
import top.wudji.modernscreenshotgallery.library.Photo;

import java.awt.Color;
import java.awt.image.BufferedImage;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WatermarkTest {
    @Test
    void prefersCapturedWorldAndLeavesMissingWorldBlank() {
        var saved = new CaptureInfo(null, null, "Survival", null);
        assertEquals("Survival", saved.worldOr("Other server"));
        assertEquals("Other server", CaptureInfo.EMPTY.worldOr("Other server"));
        assertEquals("", CaptureInfo.EMPTY.worldOr(""));
    }

    @Test
    void accentCoversEntireFrameAndCaptionAreasAreEditable() {
        var photo = new Photo(Path.of("2026-12-26_15.30.00.png"), 0, 0, CaptureInfo.EMPTY);
        var font = new PixelFont(new BufferedImage(128, 128, BufferedImage.TYPE_INT_RGB));
        var image = new BufferedImage(960, 540, BufferedImage.TYPE_INT_RGB);
        var g = image.createGraphics();
        g.setColor(new Color(0x193970));
        g.fillRect(0, 0, 960, 540);
        g.dispose();
        var mark = new Watermark(Watermark.Template.GLASS, Palette.Mode.ACCENT, Watermark.Badge.NONE,
                "Player", "Original", Watermark.time(photo), 3, false, false, false, false);
        var edited = mark.withText(Watermark.Slot.SIGNATURE, "New text");
        assertEquals("Original", mark.signature());
        assertEquals("New text", edited.signature());
        var result = edited.apply(image, photo, null, font);
        var frame = result.image();
        assertEquals(frame.getRGB(1, 1), frame.getRGB(1, frame.getHeight() - 2));
        assertEquals(image.getRGB(1, 1), frame.getRGB(300, 300));
        assertEquals(3, result.areas().stream().map(Watermark.Area::slot).distinct().count());
        var signature = result.areas().get(1);
        assertTrue(signature.height() >= 16);
        assertTrue(result.areas().getFirst().y() + result.areas().getFirst().height() <= signature.y());
    }

    @Test
    void glassKeepsHudInThePhotoAndOutOfTheBackdrop() {
        var source = new BufferedImage(320, 180, BufferedImage.TYPE_INT_RGB);
        var g = source.createGraphics();
        g.setColor(new Color(0x729DEA));
        g.fillRect(0, 0, 320, 72);
        g.setColor(new Color(0x385E32));
        g.fillRect(0, 72, 320, 108);

        var plain = new BufferedImage(352, 220, BufferedImage.TYPE_INT_ARGB);
        GlassFrame.draw(plain, source, 16, Palette.Mode.AMBIENT_LIGHT);
        assertNotEquals(plain.getRGB(176, 1), plain.getRGB(176, 218));

        g.setColor(Color.WHITE);
        g.fillRect(80, 160, 160, 20);
        g.setColor(Color.PINK);
        g.fillRect(250, 135, 48, 45);
        g.dispose();
        var withHud = new BufferedImage(352, 220, BufferedImage.TYPE_INT_ARGB);
        GlassFrame.draw(withHud, source, 16, Palette.Mode.AMBIENT_LIGHT);
        assertArrayEquals(plain.getRGB(0, 196, 352, 24, null, 0, 352),
                withHud.getRGB(0, 196, 352, 24, null, 0, 352));
        assertArrayEquals(source.getRGB(0, 12, 320, 156, null, 0, 320),
                withHud.getRGB(16, 28, 320, 156, null, 0, 320));
    }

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
                var mark = new Watermark(template, Palette.Mode.AMBIENT_LIGHT, Watermark.Badge.APPLE,
                        "山间日落", "Long signature for a panoramic landscape", Watermark.time(photo), 3, false, false, false, false);
                var font = new PixelFont(new BufferedImage(128, 128, BufferedImage.TYPE_INT_RGB));
                var result = mark.apply(source, photo, new BufferedImage(8, 8, BufferedImage.TYPE_INT_RGB), font).image();
                assertTrue(result.getHeight() >= 360);
                assertEquals(source.getRGB(0, 0), result.getRGB(result.getWidth() / 2, 180));
            }
        }
    }
}
