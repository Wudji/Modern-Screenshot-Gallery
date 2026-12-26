package top.wudji.modernscreenshotgallery.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.contents.TranslatableContents;
import top.wudji.modernscreenshotgallery.client.config.GalleryConfig;

import java.util.function.Consumer;

import static top.wudji.modernscreenshotgallery.ModernScreenshotGallery.LOGGER;

public final class GalleryAccess {
    public static final KeyMapping OPEN = new KeyMapping("key.modern_screenshot_gallery.open",
            InputConstants.KEY_K, KeyMapping.Category.MISC);

    private GalleryAccess() {
    }

    public static void attach(Screen screen, Consumer<Button> add) {
        boolean title = screen instanceof TitleScreen;
        if (!title && !(screen instanceof PauseScreen pause && pause.showsPauseMenu())) {
            return;
        }
        if ((title ? GalleryConfig.TITLE : GalleryConfig.PAUSE).get()) {
            int left = screen.width / 2 - 100;
            int x = screen.width / 2 + 108;
            int y = screen.height / 4 + 48;
            for (var child : screen.children()) {
                if (child instanceof Button button && button.isVisible()
                        && button.getMessage().getContents() instanceof TranslatableContents text) {
                    String key = text.getKey();
                    if (title ? key.equals("menu.singleplayer") || key.equals("menu.playdemo")
                            : key.equals("menu.returnToGame")) {
                        left = button.getX();
                        x = button.getRight() + 8;
                        y = button.getY();
                        break;
                    }
                }
            }
            for (var child : screen.children()) {
                if (child instanceof AbstractWidget widget && widget.isVisible()
                        && widget.getY() < y + 20 && widget.getBottom() > y
                        && widget.getX() < x + 20 && widget.getRight() > x) {
                    x = widget.getRight() + 4;
                }
            }
            if (x + 20 > screen.width) {
                x = Math.max(0, left - 28);
            }
            Button gallery = new Button(x, y, 20, 20, PhotoScreen.label("name"), button -> open(screen),
                    narration -> narration.get()) {
                @Override
                protected void extractContents(GuiGraphicsExtractor graphics) {
                    extractDefaultSprite(graphics);
                    int x = getX() + 3;
                    int y = getY() + 4;
                    graphics.fill(x, y, x + 14, y + 12, 0xff313135);
                    graphics.fill(x + 1, y + 1, x + 13, y + 11, -1);
                    graphics.fill(x + 2, y + 2, x + 12, y + 9, 0xff79b6e7);
                    graphics.fill(x + 9, y + 3, x + 11, y + 5, 0xffffd65e);
                    for (int i = 0; i < 10; i++) {
                        int peak = Math.max(5 - Math.abs(i - 3), 3 - Math.abs(i - 8));
                        graphics.fill(x + 2 + i, y + 9 - peak, x + 3 + i, y + 9, 0xff397348);
                    }
                }
            };
            gallery.setTooltip(Tooltip.create(PhotoScreen.label("name")));
            add.accept(gallery);
        }
    }

    public static void tick(Minecraft client) {
        while (OPEN.consumeClick()) {
            if (client.gui.screen() == null && client.player != null) {
                open(null);
            }
        }
    }

    private static void open(Screen parent) {
        LOGGER.debug("Opening screenshot gallery on {}", Thread.currentThread().getName());
        Minecraft.getInstance().gui.setScreen(new GalleryScreen(parent));
    }
}
