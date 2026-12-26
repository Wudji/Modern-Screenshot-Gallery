package top.wudji.modernscreenshotgallery.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.lwjgl.sdl.SDLProperties;
import org.lwjgl.sdl.SDLVideo;
import org.lwjgl.system.Platform;
import top.wudji.modernscreenshotgallery.clipboard.ImageClipboard;

import java.awt.image.BufferedImage;
import java.nio.file.Path;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

import static top.wudji.modernscreenshotgallery.ModernScreenshotGallery.LOGGER;
import static top.wudji.modernscreenshotgallery.ModernScreenshotGallery.MOD_ID;

public abstract class PhotoScreen extends Screen {
    protected static final ExecutorService WORKERS = Executors.newFixedThreadPool(2,
            Thread.ofPlatform().daemon().name("Gallery-", 1).factory());
    protected final Screen parent;
    protected final Path folder;
    private Component notice;
    private long expires;

    protected PhotoScreen(Screen parent, String key) {
        super(label(key));
        this.parent = parent;
        folder = minecraft.gameDirectory.toPath().resolve("screenshots");
    }

    public static Component label(String key, Object... values) {
        return Component.translatable(MOD_ID + "." + key, values);
    }

    protected Button button(int x, int y, int width, Component text, Runnable action) {
        return addRenderableWidget(Button.builder(text, button -> action.run()).bounds(x, y, width, 20).build());
    }

    protected EditBox field(int x, int y, int width, String hint, String value, Consumer<String> changed) {
        EditBox box = addRenderableWidget(new EditBox(font, x, y, width, 18, label(hint)));
        box.setHint(label(hint));
        box.setMaxLength(128);
        box.setValue(value);
        box.setResponder(changed);
        return box;
    }

    protected <T> void background(Callable<T> work, Consumer<T> complete) {
        WORKERS.execute(() -> {
            try {
                T result = work.call();
                minecraft.execute(() -> {
                    if (minecraft.gui.screen() == this) {
                        complete.accept(result);
                    }
                });
            } catch (Exception error) {
                LOGGER.warn("Gallery operation failed", error);
                minecraft.execute(() -> {
                    if (minecraft.gui.screen() == this) {
                        failure(error);
                    }
                });
            }
        });
    }

    protected void copy(Callable<BufferedImage> render) {
        long owner = 0;
        if (Platform.get() == Platform.WINDOWS) {
            int properties = SDLVideo.SDL_GetWindowProperties(minecraft.getWindow().handle());
            owner = SDLProperties.SDL_GetPointerProperty(properties, SDLVideo.SDL_PROP_WINDOW_WIN32_HWND_POINTER, 0);
        }
        long windowHandle = owner;
        notice(label("loading"));
        background(() -> {
            ImageClipboard.copy(render.call(), windowHandle);
            return label("imageCopied");
        }, this::notice);
    }

    protected void failure(Exception error) {
        String message = error.getMessage();
        if (message != null && (message.contains("wl-copy") || message.contains("xclip"))) {
            notice(label("installClipboard", message.contains("wl-copy") ? "wl-clipboard" : "xclip"));
        } else {
            notice(label("failed", message != null ? message : error.getClass().getSimpleName()));
        }
    }

    protected void notice(Component message) {
        notice = message;
        expires = System.currentTimeMillis() + 4000;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        super.extractRenderState(graphics);
        if (notice != null && System.currentTimeMillis() < expires) {
            String line = font.plainSubstrByWidth(notice.getString(), width - 18);
            int half = font.width(line) / 2 + 5;
            graphics.fill(width / 2 - half, 28, width / 2 + half, 45, 0xee111111);
            graphics.centeredText(font, line, width / 2, 32, 0xffffdd77);
        }
    }

    @Override
    public void onClose() {
        minecraft.gui.setScreen(parent);
    }
}
