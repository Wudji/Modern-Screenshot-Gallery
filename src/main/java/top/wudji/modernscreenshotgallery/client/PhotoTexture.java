package top.wudji.modernscreenshotgallery.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.textures.FilterMode;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.texture.TextureResources;

import java.awt.image.BufferedImage;

public final class PhotoTexture implements AutoCloseable {
    private final TextureResources texture;
    private final int width;
    private final int height;

    public PhotoTexture(BufferedImage image) {
        width = image.getWidth();
        height = image.getHeight();
        try (var pixels = new NativeImage(width, height, false)) {
            int[] row = new int[width];
            for (int y = 0; y < height; y++) {
                image.getRGB(0, y, width, 1, row, 0, width);
                for (int x = 0; x < width; x++) {
                    pixels.setPixel(x, y, row[x]);
                }
            }
            texture = TextureResources.from2dImage(() -> "Gallery", pixels,
                    RenderSystem.getSamplerCache().getRepeat(FilterMode.LINEAR));
        }
    }

    public record Bounds(int x, int y, int width, int height) {
        public boolean contains(double px, double py) {
            return px >= x && py >= y && px < x + width && py < y + height;
        }
    }

    public Bounds draw(GuiGraphicsExtractor graphics, int centerX, int centerY, int maxWidth, int maxHeight) {
        double scale = Math.min((double) maxWidth / width, (double) maxHeight / height);
        int w = Math.max(1, (int) Math.round(width * scale));
        int h = Math.max(1, (int) Math.round(height * scale));
        int x = centerX - w / 2;
        int y = centerY - h / 2;
        graphics.blit(texture.textureView(), texture.sampler(), x, y, x + w, y + h, 0, 1, 0, 1);
        return new Bounds(x, y, w, h);
    }

    @Override
    public void close() {
        texture.close();
    }
}
