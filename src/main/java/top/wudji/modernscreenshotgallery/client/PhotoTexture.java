package top.wudji.modernscreenshotgallery.client;

import com.mojang.blaze3d.platform.NativeImage;
//? if >=26.4 {
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.textures.FilterMode;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.texture.TextureResources;
//?} else if >=26.1 {
/*import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import java.util.concurrent.atomic.AtomicLong;
*///?} else if >=1.21.11 {
/*import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import java.util.concurrent.atomic.AtomicLong;
*///?} else {
/*import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
*///?}

import java.awt.image.BufferedImage;

import static top.wudji.modernscreenshotgallery.ModernScreenshotGallery.MOD_ID;

public final class PhotoTexture implements AutoCloseable {
    //? if >=26.4 {
    private final TextureResources texture;
    //?} else if >=1.21.11 {
    /*private static final AtomicLong IDS = new AtomicLong();
    private final Identifier id;
    private final DynamicTexture texture;
    *///?} else {
    /*private final ResourceLocation id;
    private final DynamicTexture texture;
    *///?}
    private final int width;
    private final int height;

    public record Pixels(int width, int height, int[] abgr) {
        public static Pixels prepare(BufferedImage image) {
            int width = image.getWidth();
            int height = image.getHeight();
            int[] pixels = image.getRGB(0, 0, width, height, null, 0, width);
            for (int i = 0; i < pixels.length; i++) {
                int c = pixels[i];
                pixels[i] = (c & 0xff00ff00) | ((c & 0xff) << 16) | ((c >> 16) & 0xff);
            }
            return new Pixels(width, height, pixels);
        }
    }

    public PhotoTexture(Pixels image) {
        width = image.width;
        height = image.height;
        //? if >=26.4 {
        try (var pixels = new NativeImage(width, height, false)) {
            pixels.getPixelBytes().asIntBuffer().put(image.abgr);
            texture = TextureResources.from2dImage(() -> "Gallery", pixels,
                    RenderSystem.getSamplerCache().getRepeat(FilterMode.LINEAR));
        }
        //?} else if >=1.21.11 {
        /*var pixels = new NativeImage(NativeImage.Format.RGBA, width, height, false);
        for (int y = 0; y < height; y++) {
            int row = y * width;
            for (int x = 0; x < width; x++) {
                pixels.setPixelABGR(x, y, image.abgr[row + x]);
            }
        }
        texture = new DynamicTexture(() -> "Gallery", pixels);
        texture.upload();
        id = McCompat.id(MOD_ID, "dynamic/photo_" + IDS.incrementAndGet());
        Minecraft.getInstance().getTextureManager().register(id, texture);
        *///?} else {
        /*var pixels = new NativeImage(NativeImage.Format.RGBA, width, height, false);
        for (int y = 0; y < height; y++) {
            int row = y * width;
            for (int x = 0; x < width; x++) {
                pixels.setPixelRGBA(x, y, image.abgr[row + x]);
            }
        }
        texture = new DynamicTexture(pixels);
        texture.upload();
        id = Minecraft.getInstance().getTextureManager().register("msg_photo", texture);
        *///?}
    }

    public record Bounds(int x, int y, int width, int height) {
        public boolean contains(double px, double py) {
            return px >= x && py >= y && px < x + width && py < y + height;
        }
    }

    public Bounds draw(CompatGui gui, int centerX, int centerY, int maxWidth, int maxHeight) {
        double scale = Math.min((double) maxWidth / width, (double) maxHeight / height);
        int w = Math.max(1, (int) Math.round(width * scale));
        int h = Math.max(1, (int) Math.round(height * scale));
        int x = centerX - w / 2;
        int y = centerY - h / 2;
        blitRect(gui, x, y, w, h);
        return new Bounds(x, y, w, h);
    }

    void drawPreview(CompatGui gui, PreviewZoom view, double centerX, double centerY) {
        var pose = gui.raw().pose();
        //? if >=1.21.11 {
        pose.pushMatrix();
        view.apply(pose, centerX, centerY);
        blitRect(gui, 0, 0, width, height);
        pose.popMatrix();
        //?} else {
        /*pose.pushPose();
        pose.translate(view.translateX(centerX), view.translateY(centerY), 0);
        float s = view.drawScale();
        pose.scale(s, s, 1);
        blitRect(gui, 0, 0, width, height);
        pose.popPose();
        *///?}
    }

    private void blitRect(CompatGui gui, int x, int y, int w, int h) {
        //? if >=26.4 {
        gui.raw().blit(texture.textureView(), texture.sampler(), x, y, x + w, y + h, 0, 1, 0, 1);
        //?} else if >=1.21.11 {
        /*gui.raw().blit(id, x, y, x + w, y + h, 0f, 1f, 0f, 1f);
        *///?} else {
        /*gui.raw().blit(id, x, y, w, h, 0f, 0f, width, height, width, height);
        *///?}
    }

    @Override
    public void close() {
        //? if >=26.4 {
        texture.close();
        //?} else {
        /*Minecraft.getInstance().getTextureManager().release(id);
        texture.close();
        *///?}
    }
}
