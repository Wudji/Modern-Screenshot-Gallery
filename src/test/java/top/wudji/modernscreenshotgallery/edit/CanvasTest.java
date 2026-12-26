package top.wudji.modernscreenshotgallery.edit;

import org.junit.jupiter.api.Test;

import java.awt.image.BufferedImage;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

class CanvasTest {
    @Test
    void arrowEndsAtThePointWithNoRoundCapPastTheTip() {
        var image = new BufferedImage(500, 500, BufferedImage.TYPE_INT_ARGB);
        var points = List.of(new CanvasEdit.Point(.2, .5), new CanvasEdit.Point(.8, .5));
        new CanvasEdit(CanvasEdit.Tool.ARROW, points, 0xff4848, 10, "").apply(image);
        assertEquals(0xffff4848, image.getRGB(340, 250));
        assertEquals(0xffff4848, image.getRGB(352, 269));
        assertEquals(0, image.getRGB(398, 253));
        assertEquals(0, image.getRGB(402, 250));

        var diagonal = List.of(new CanvasEdit.Point(.2, .2), new CanvasEdit.Point(.8, .8));
        new CanvasEdit(CanvasEdit.Tool.ARROW, diagonal, 0xff4848, 10, "").apply(image);
        assertEquals(0xffff4848, image.getRGB(398, 398));
        assertEquals(0, image.getRGB(401, 401));
    }

    @Test
    void editsAreIndependentAndScaleToImageSize() {
        var source = new BufferedImage(400, 200, BufferedImage.TYPE_INT_RGB);
        source.setRGB(0, 0, 0xffffaa33);
        for (var preset : ColorGrade.Preset.values()) {
            var result = ColorGrade.apply(source, preset.valuesCopy());
            assertEquals(255, result.getRGB(0, 0) >>> 24);
            if (preset == ColorGrade.Preset.NOIR) {
                int pixel = result.getRGB(0, 0);
                assertEquals(pixel & 255, pixel >> 16 & 255);
            }
        }
        var points = List.of(new CanvasEdit.Point(0, 0), new CanvasEdit.Point(.5, .5));
        var image = ColorGrade.apply(source, ColorGrade.Preset.ORIGINAL.valuesCopy());
        new CanvasEdit(CanvasEdit.Tool.MOSAIC, points, 0, 4, "").apply(image);
        assertNotEquals(source.getRGB(0, 0), image.getRGB(0, 0));
        var crop = new CanvasEdit(CanvasEdit.Tool.CROP, points, 0, 0, "").apply(image);
        assertEquals(200, crop.getWidth());
        var rotated = new CanvasEdit(CanvasEdit.Tool.ROTATE, List.of(), 0, 0, "").apply(crop);
        assertEquals(100, rotated.getWidth());
        assertEquals(0xffffaa33, source.getRGB(0, 0));
    }
}
