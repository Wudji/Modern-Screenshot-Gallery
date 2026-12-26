package top.wudji.modernscreenshotgallery.client;

import net.minecraft.client.Minecraft;
//? if >=26.1 {
import net.minecraft.client.gui.GuiGraphicsExtractor;
//?} else {
/*import net.minecraft.client.gui.GuiGraphics;
*///?}
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
//? if >=1.21.11 {
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
//?}
import net.minecraft.network.chat.Component;
import top.wudji.modernscreenshotgallery.clipboard.ImageClipboard;

import java.awt.image.BufferedImage;
import java.nio.file.Path;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;

import static top.wudji.modernscreenshotgallery.ModernScreenshotGallery.LOGGER;
import static top.wudji.modernscreenshotgallery.ModernScreenshotGallery.MOD_ID;

public abstract class PhotoScreen extends Screen {
    private static final AtomicInteger WORKER_IDS = new AtomicInteger(1);
    protected static final ExecutorService WORKERS = Executors.newFixedThreadPool(2, task -> {
        Thread thread = new Thread(task, "Gallery-" + WORKER_IDS.getAndIncrement());
        thread.setDaemon(true);
        return thread;
    });
    protected final Minecraft client;
    protected final Screen parent;
    protected final Path folder;
    private Component notice;
    private long expires;
    //? if <1.21.11 {
    /*private long lastClickAt;
    private double lastClickX;
    private double lastClickY;
    private int lastClickButton = -1;
    *///?}

    protected PhotoScreen(Screen parent, String key) {
        super(label(key));
        this.client = Minecraft.getInstance();
        this.parent = parent;
        folder = client.gameDirectory.toPath().resolve("screenshots");
    }

    public static Component label(String key, Object... values) {
        return Component.translatable(MOD_ID + "." + key, values);
    }

    protected Button button(int x, int y, int width, Component text, Runnable action) {
        return addRenderableWidget(Button.builder(text, button -> action.run()).bounds(x, y, width, 20).build());
    }

    protected void icon(int x, int y, String sprite, Component name, Runnable action) {
        addRenderableWidget(new IconButton(x, y, 24, 20, sprite, name, true, true, action));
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
                client.execute(() -> {
                    if (McCompat.currentScreen(client) == this) {
                        complete.accept(result);
                    }
                });
            } catch (Exception error) {
                LOGGER.warn("Gallery operation failed", error);
                client.execute(() -> {
                    if (McCompat.currentScreen(client) == this) {
                        failure(error);
                    }
                });
            }
        });
    }

    protected void copy(Callable<BufferedImage> render) {
        long windowHandle = McCompat.win32Handle(client);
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

    protected void renderScreen(CompatGui gui) {
        renderWidgets(gui);
    }

    protected final void renderWidgets(CompatGui gui) {
        //? if >=26.4 {
        super.extractRenderState(gui.raw());
        //?} else if >=26.1 {
        /*super.extractRenderState(gui.raw(), gui.mouseX(), gui.mouseY(), 0f);
        *///?} else {
        /*super.render(gui.raw(), gui.mouseX(), gui.mouseY(), 0f);
        *///?}
    }

    private void drawNotice(CompatGui gui) {
        if (notice != null && System.currentTimeMillis() < expires) {
            String line = font.plainSubstrByWidth(notice.getString(), width - 18);
            int half = font.width(line) / 2 + 5;
            gui.fill(width / 2 - half, 28, width / 2 + half, 45, 0xee111111);
            gui.centeredText(font, line, width / 2, 32, 0xffffdd77);
        }
    }

    //? if >=26.4 {
    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        CompatGui gui = new CompatGui(graphics, graphics.mouseX(), graphics.mouseY());
        renderScreen(gui);
        drawNotice(gui);
    }
    //?} else if >=26.1 {
    /*@Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        CompatGui gui = new CompatGui(graphics, mouseX, mouseY);
        renderScreen(gui);
        drawNotice(gui);
    }
    *///?} else {
    /*@Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        //? if <1.21 {
        /^super.renderBackground(graphics);
        ^///?} else if <1.21.11 {
        /^super.renderBackground(graphics, mouseX, mouseY, partialTick);
        ^///?}
        CompatGui gui = new CompatGui(graphics, mouseX, mouseY);
        renderScreen(gui);
        drawNotice(gui);
    }
    *///?}

    //? if >=1.21 && <1.21.11 {
    /*@Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        // Screen.render calls this again during renderWidgets, after the photo has been drawn.
    }
    *///?}

    protected boolean pointerDown(double x, double y, int button, boolean twice) {
        return false;
    }

    protected boolean afterPointerDown(double x, double y, int button, boolean twice) {
        return false;
    }

    protected boolean pointerDrag(double x, double y, int button, double dx, double dy) {
        return false;
    }

    protected boolean pointerUp(double x, double y, int button) {
        return false;
    }

    protected boolean keyDown(int key, int modifiers) {
        return false;
    }

    protected boolean keyUp(int key, int modifiers) {
        return false;
    }

    //? if >=1.21.11 {
    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean twice) {
        return pointerDown(event.x(), event.y(), event.button(), twice)
                || super.mouseClicked(event, twice)
                || afterPointerDown(event.x(), event.y(), event.button(), twice);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        return pointerDrag(event.x(), event.y(), event.button(), dx, dy) || super.mouseDragged(event, dx, dy);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        return pointerUp(event.x(), event.y(), event.button()) || super.mouseReleased(event);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        return keyDown(event.input(), event.modifiers()) || super.keyPressed(event);
    }

    @Override
    public boolean keyReleased(KeyEvent event) {
        return keyUp(event.input(), event.modifiers()) || super.keyReleased(event);
    }
    //?} else {
    /*@Override
    public boolean mouseClicked(double x, double y, int button) {
        long now = System.currentTimeMillis();
        boolean twice = button == lastClickButton && now - lastClickAt <= 250
                && Math.abs(x - lastClickX) < 4 && Math.abs(y - lastClickY) < 4;
        lastClickAt = twice ? 0 : now;
        lastClickX = x;
        lastClickY = y;
        lastClickButton = button;
        return pointerDown(x, y, button, twice)
                || super.mouseClicked(x, y, button)
                || afterPointerDown(x, y, button, twice);
    }

    @Override
    public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
        return pointerDrag(x, y, button, dx, dy) || super.mouseDragged(x, y, button, dx, dy);
    }

    @Override
    public boolean mouseReleased(double x, double y, int button) {
        return pointerUp(x, y, button) || super.mouseReleased(x, y, button);
    }

    @Override
    public boolean keyPressed(int key, int scancode, int modifiers) {
        return keyDown(key, modifiers) || super.keyPressed(key, scancode, modifiers);
    }

    @Override
    public boolean keyReleased(int key, int scancode, int modifiers) {
        return keyUp(key, modifiers) || super.keyReleased(key, scancode, modifiers);
    }
    *///?}

    @Override
    public void onClose() {
        McCompat.setScreen(client, parent);
    }
}
