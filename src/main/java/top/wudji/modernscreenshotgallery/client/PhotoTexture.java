package top.wudji.modernscreenshotgallery.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.textures.FilterMode;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.texture.TextureResources;
import net.minecraft.util.ARGB;

import java.awt.image.BufferedImage;

public final class PhotoTexture implements AutoCloseable {
    private final TextureResources texture;
    private final int width;
    private final int height;

    public record Pixels(int width, int height, int[] abgr) {
        public static Pixels prepare(BufferedImage image) {
            int width = image.getWidth();
            int height = image.getHeight();
            int[] pixels = image.getRGB(0, 0, width, height, null, 0, width);
            for (int i = 0; i < pixels.length; i++) {
                pixels[i] = ARGB.toABGR(pixels[i]);
            }
            return new Pixels(width, height, pixels);
        }
    }

    public PhotoTexture(Pixels image) {
        width = image.width;
        height = image.height;
        try (var pixels = new NativeImage(width, height, false)) {
            pixels.getPixelBytes().asIntBuffer().put(image.abgr);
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

    void drawPreview(GuiGraphicsExtractor graphics, PreviewZoom view, double centerX, double centerY) {
        var pose = graphics.pose();
        pose.pushMatrix();
        view.apply(pose, centerX, centerY);
        graphics.blit(texture.textureView(), texture.sampler(), 0, 0, width, height, 0, 1, 0, 1);
        pose.popMatrix();
    }

    @Override
    public void close() {
        texture.close();
    }
}
