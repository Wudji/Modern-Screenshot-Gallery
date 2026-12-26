package top.wudji.modernscreenshotgallery.client.config;

import org.junit.jupiter.api.Test;
import top.wudji.modernscreenshotgallery.edit.Palette;
import top.wudji.modernscreenshotgallery.edit.PixelFont;
import top.wudji.modernscreenshotgallery.edit.Watermark;
import top.wudji.modernscreenshotgallery.library.CaptureInfo;
import top.wudji.modernscreenshotgallery.library.Photo;

import java.awt.image.BufferedImage;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CaptionSourceTest {
    private static final Path FILE = Path.of("2026-12-26_15.30.00.png");

    @Test
    void onlyOffersFieldsPresentInTheScreenshot() {
        assertTrue(CaptionSource.captured(new Photo(FILE, 0, 0, CaptureInfo.EMPTY)).isEmpty());
        var partial = new Photo(FILE, 0, 0, new CaptureInfo(" ", "plains", null, ""));
        assertEquals(List.of(CaptionSource.CAPTURED_BIOME), CaptionSource.captured(partial));

        var photo = new Photo(FILE, 0, 0, new CaptureInfo("FOV 70", "plains", "Survival", "1, 2, 3"));
        assertEquals(List.of("Survival", "FOV 70", "plains", "1, 2, 3"),
                CaptionSource.captured(photo).stream().map(source -> source.resolve(photo, "")).toList());
        assertEquals("", CaptionSource.CAPTURED_COORDS.resolve(partial, "1, 2, 3"));
    }

    @Test
    void onlyRendersTheChosenFieldInTheEditedSlot() {
        var photo = new Photo(FILE, 0, 0, new CaptureInfo("FOV 70", "plains", "Survival", "1, 2, 3"));
        var image = new BufferedImage(640, 360, BufferedImage.TYPE_INT_RGB);
        var font = new PixelFont(new BufferedImage(128, 128, BufferedImage.TYPE_INT_RGB));
        for (var template : Watermark.Template.values()) {
            var mark = new Watermark(template, Palette.Mode.WHITE, Watermark.Badge.NONE, "", "", "", 3);
            assertTrue(mark.apply(image, photo, null, font).areas().isEmpty());
            var edited = mark.withText(Watermark.Slot.CAPTION, CaptionSource.CAPTURED_BIOME.resolve(photo, ""));
            assertEquals("plains", edited.caption());
            var areas = edited.apply(image, photo, null, font).areas();
            assertEquals(1, areas.size());
            assertEquals(Watermark.Slot.CAPTION, areas.getFirst().slot());
        }
    }
}
