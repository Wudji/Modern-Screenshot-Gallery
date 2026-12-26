package top.wudji.modernscreenshotgallery.client.config;

import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraftforge.common.ForgeConfigSpec;
import top.wudji.modernscreenshotgallery.client.CompatGui;
import top.wudji.modernscreenshotgallery.client.McCompat;
import top.wudji.modernscreenshotgallery.client.PhotoScreen;
import top.wudji.modernscreenshotgallery.edit.Palette;
import top.wudji.modernscreenshotgallery.edit.Watermark;

import java.util.Locale;

public final class ConfigScreen extends PhotoScreen {
    private static final String[] PAGES = {"general", "metadata", "watermark"};
    private int page;
    private int left;
    private int top;
    private int span;

    public ConfigScreen(Screen parent) {
        super(parent, "settings");
    }

    @Override
    protected void init() {
        span = Math.min(142, (width - 20) / PAGES.length);
        left = (width - span * PAGES.length) / 2;
        top = Math.max(57, height / 2 - 60);
        for (int i = 0; i < PAGES.length; i++) {
            int index = i;
            button(left + i * span, top - 25, span - 2, label(PAGES[i]), () -> {
                page = index;
                rebuildWidgets();
            }).active = i != page;
        }
        switch (page) {
            case 0 -> {
                toggle(0, "titleButton", GalleryConfig.TITLE);
                toggle(1, "pauseButton", GalleryConfig.PAUSE);
                toggle(2, "quick", GalleryConfig.CHAT);
                option(3, label("columns", GalleryConfig.COLUMNS.get()), () -> {
                    int count = GalleryConfig.COLUMNS.get();
                    GalleryConfig.set(GalleryConfig.COLUMNS, count == 8 ? 2 : count + 1);
                    rebuildWidgets();
                });
                option(4, label("limit", GalleryConfig.LIMIT.get()), () -> {
                    int limit = GalleryConfig.LIMIT.get();
                    GalleryConfig.set(GalleryConfig.LIMIT, limit >= 160 ? 40 : Math.min(160, limit + 40));
                    rebuildWidgets();
                });
            }
            case 1 -> {
                toggle(0, "embed", GalleryConfig.EMBED);
                toggle(1, "graphics", GalleryConfig.GRAPHICS);
                toggle(2, "biome", GalleryConfig.BIOME);
                toggle(3, "world", GalleryConfig.WORLD);
                toggle(4, "coords", GalleryConfig.COORDS);
            }
            case 2 -> {
                cycle(0, GalleryConfig.TEMPLATE, Watermark.Template.values());
                cycle(1, GalleryConfig.PALETTE, Palette.Mode.values());
                cycle(2, GalleryConfig.BADGE, Watermark.Badge.values());
                field(left + 1, top + 71, span * PAGES.length - 4, "signature", GalleryConfig.SIGNATURE.get(),
                        value -> {
                            GalleryConfig.SIGNATURE.set(value);
                            GalleryConfig.SIGNATURE_SOURCE.set(value.isBlank()
                                    ? CaptionSource.AUTO_WORLD : CaptionSource.CUSTOM);
                        });
            }
        }
        button(width / 2 - 80, height - 27, 160, CommonComponents.GUI_DONE, this::onClose);
    }

    private <T extends Enum<T>> void cycle(int row, ForgeConfigSpec.EnumValue<T> value, T[] choices) {
        option(row, label(value.get().name().toLowerCase(Locale.ROOT)), () -> {
            GalleryConfig.set(value, choices[(value.get().ordinal() + 1) % choices.length]);
            rebuildWidgets();
        });
    }

    @Override
    public void removed() {
        GalleryConfig.SPEC.save();
    }

    private void option(int row, Component text, Runnable action) {
        button(left, top + row * 23, span * PAGES.length - 2, text, action);
    }

    private void toggle(int row, String name, ForgeConfigSpec.BooleanValue value) {
        Component text = Component.empty().append(label(name)).append("  ")
                .append(value.get() ? CommonComponents.OPTION_ON : CommonComponents.OPTION_OFF);
        if (value == GalleryConfig.COORDS) {
            text = McCompat.colored(text, 0xff6666);
        }
        option(row, text, () -> {
            if (!value.get() && (value == GalleryConfig.EMBED || value == GalleryConfig.COORDS)) {
                McCompat.setScreen(client, new ConfirmScreen(yes -> {
                    if (yes) {
                        GalleryConfig.set(value, true);
                    }
                    McCompat.setScreen(client, this);
                }, label(name), label("metadataWarning")));
            } else {
                GalleryConfig.set(value, !value.get());
                rebuildWidgets();
            }
        });
    }

    @Override
    protected void renderScreen(CompatGui gui) {
        gui.fill(0, 0, width, height, 0x80000000);
        gui.centeredText(font, title, width / 2, top - 45, -1);
        renderWidgets(gui);
    }
}
