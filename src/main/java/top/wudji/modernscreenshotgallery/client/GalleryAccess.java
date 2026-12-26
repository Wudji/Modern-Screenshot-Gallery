package top.wudji.modernscreenshotgallery.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;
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
            add.accept(Button.builder(Component.literal("▣"), button -> open(screen))
                    .bounds(6, 6, 20, 20).tooltip(Tooltip.create(PhotoScreen.label("name"))).build());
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
