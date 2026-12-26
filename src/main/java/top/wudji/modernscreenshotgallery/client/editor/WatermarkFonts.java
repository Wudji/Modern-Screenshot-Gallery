package top.wudji.modernscreenshotgallery.client.editor;

import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import top.wudji.modernscreenshotgallery.edit.PixelFont;

import javax.imageio.ImageIO;
import javax.imageio.stream.MemoryCacheImageInputStream;
import java.io.IOException;
import java.io.UncheckedIOException;

import static top.wudji.modernscreenshotgallery.ModernScreenshotGallery.LOGGER;

final class WatermarkFonts {
    private PixelFont font;

    synchronized PixelFont get() {
        if (font != null) {
            return font;
        }
        var resources = Minecraft.getInstance().getResourceManager();
        try (var stream = resources.open(Identifier.withDefaultNamespace("textures/font/ascii.png"))) {
            font = new PixelFont(ImageIO.read(new MemoryCacheImageInputStream(stream)));
        } catch (IOException error) {
            throw new UncheckedIOException(error);
        }
        try (var stream = resources.open(Identifier.withDefaultNamespace("font/unifont.zip"))) {
            font.readUnicode(stream);
        } catch (IOException error) {
            LOGGER.warn("Cannot load Unifont for watermarks", error);
        }
        return font;
    }
}
