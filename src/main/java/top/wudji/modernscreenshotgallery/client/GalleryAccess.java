package top.wudji.modernscreenshotgallery.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.contents.TranslatableContents;
import top.wudji.modernscreenshotgallery.client.config.GalleryConfig;

import java.util.function.Consumer;

import static top.wudji.modernscreenshotgallery.ModernScreenshotGallery.LOGGER;

public final class GalleryAccess {
    public static final KeyMapping OPEN = McCompat.keyMapping(
            "key.modern_screenshot_gallery.open", InputConstants.UNKNOWN.getValue());

    private GalleryAccess() {
    }

    public static void attach(Screen screen, Consumer<Button> add) {
        boolean title = screen instanceof TitleScreen;
        if (!title && !(screen instanceof PauseScreen pause && McCompat.showsPauseMenu(pause))) {
            return;
        }
        if ((title ? GalleryConfig.TITLE : GalleryConfig.PAUSE).get()) {
            int left = screen.width / 2 - 100;
            int x = screen.width / 2 + 108;
            int y = screen.height / 4 + 48;
            for (var child : screen.children()) {
                if (child instanceof Button button && McCompat.isVisible(button)
                        && button.getMessage().getContents() instanceof TranslatableContents text) {
                    String key = text.getKey();
                    if (title ? key.equals("menu.singleplayer") || key.equals("menu.playdemo")
                            : key.equals("menu.returnToGame")) {
                        left = button.getX();
                        x = McCompat.widgetRight(button) + 8;
                        y = button.getY();
                        break;
                    }
                }
            }
            for (var child : screen.children()) {
                if (child instanceof AbstractWidget widget && McCompat.isVisible(widget)
                        && widget.getY() < y + 20 && McCompat.widgetBottom(widget) > y
                        && widget.getX() < x + 20 && McCompat.widgetRight(widget) > x) {
                    x = McCompat.widgetRight(widget) + 4;
                }
            }
            if (x + 20 > screen.width) {
                x = Math.max(0, left - 28);
            }
            int bx = x;
            int by = y;
            Button gallery = new IconButton(bx, by, 20, 20, PhotoScreen.label("name"), () -> open(screen), gui -> {
                int gx = bx + 3;
                int gy = by + 4;
                gui.fill(gx, gy, gx + 14, gy + 12, 0xff313135);
                gui.fill(gx + 1, gy + 1, gx + 13, gy + 11, -1);
                gui.fill(gx + 2, gy + 2, gx + 12, gy + 9, 0xff79b6e7);
                gui.fill(gx + 9, gy + 3, gx + 11, gy + 5, 0xffffd65e);
                for (int i = 0; i < 10; i++) {
                    int peak = Math.max(5 - Math.abs(i - 3), 3 - Math.abs(i - 8));
                    gui.fill(gx + 2 + i, gy + 9 - peak, gx + 3 + i, gy + 9, 0xff397348);
                }
            });
            add.accept(gallery);
        }
    }

    public static void tick(Minecraft client) {
        while (OPEN.consumeClick()) {
            if (McCompat.currentScreen(client) == null && client.player != null) {
                open(null);
            }
        }
    }

    private static void open(Screen parent) {
        LOGGER.debug("Opening screenshot gallery on {}", Thread.currentThread().getName());
        McCompat.setScreen(Minecraft.getInstance(), new GalleryScreen(parent));
    }
}
