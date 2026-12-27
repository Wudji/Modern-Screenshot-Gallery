package top.wudji.modernscreenshotgallery.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
//? if >=26.1 {
import net.minecraft.client.gui.GuiGraphicsExtractor;
//?} else {
/*import net.minecraft.client.gui.GuiGraphics;
*///?}
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
//? if >=1.21.11 {
import net.minecraft.resources.Identifier;
//?} else {
/*import net.minecraft.resources.ResourceLocation;
*///?}

import java.util.function.Consumer;

import static top.wudji.modernscreenshotgallery.ModernScreenshotGallery.MOD_ID;

public final class IconButton extends Button {
    //? if >=1.21.11 {
    private final Identifier sprite;
    private final Identifier texture;
    //?} else {
    /*private final ResourceLocation sprite;
    private final ResourceLocation texture;
    *///?}
    private final boolean iconOnly;
    private final Consumer<CompatGui> customIcon;

    public IconButton(int x, int y, int width, int height, String icon, Component message, Runnable action) {
        this(x, y, width, height, icon, message, true, action, null);
    }

    static IconButton withLabel(int x, int y, int width, int height, String icon, Component message, Runnable action) {
        return new IconButton(x, y, width, height, icon, message, false, action, null);
    }

    public IconButton(int x, int y, int width, int height, Component message, Runnable action,
                      Consumer<CompatGui> customIcon) {
        this(x, y, width, height, null, message, true, action, customIcon);
    }

    private IconButton(int x, int y, int width, int height, String icon, Component message,
                       boolean iconOnly, Runnable action, Consumer<CompatGui> customIcon) {
        super(x, y, width, height, message, button -> action.run(), DEFAULT_NARRATION);
        this.sprite = icon == null ? null : McCompat.id(MOD_ID, icon);
        this.texture = icon == null ? null : McCompat.id(MOD_ID, "textures/gui/sprites/" + icon + ".png");
        this.iconOnly = iconOnly;
        this.customIcon = customIcon;
        if (iconOnly) {
            setTooltip(Tooltip.create(message));
        }
    }

    //? if >=26.4 {
    @Override
    protected void extractContents(GuiGraphicsExtractor graphics) {
        extractDefaultSprite(graphics);
        drawContent(new CompatGui(graphics, graphics.mouseX(), graphics.mouseY()));
    }
    //?} else if >=26.1 {
    /*@Override
    protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        extractDefaultSprite(graphics);
        drawContent(new CompatGui(graphics, mouseX, mouseY));
    }
    *///?} else if >=1.21.11 {
    /*@Override
    protected void renderContents(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderDefaultSprite(graphics);
        drawContent(new CompatGui(graphics, mouseX, mouseY));
    }
    *///?} else {
    /*@Override
    protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.renderWidget(graphics, mouseX, mouseY, partialTick);
        drawContent(new CompatGui(graphics, mouseX, mouseY));
    }
    *///?}

    private void drawContent(CompatGui gui) {
        if (customIcon != null) {
            customIcon.accept(gui);
            return;
        }
        int size = 16;
        if (iconOnly) {
            gui.icon(sprite, texture, getX() + (width - size) / 2, getY() + (height - size) / 2, size);
        } else {
            Font font = Minecraft.getInstance().font;
            int iconX = getX() + 3;
            int iconY = getY() + (height - size) / 2;
            gui.icon(sprite, texture, iconX, iconY, size);
            int textColor = active ? 0xffffffff : 0xffa0a0a0;
            gui.text(font, font.plainSubstrByWidth(getMessage().getString(), width - 30),
                    iconX + size + 3, getY() + (height - 8) / 2, textColor);
        }
    }

    //? if <1.21.11 {
    /*@Override
    public void renderString(GuiGraphics graphics, Font font, int color) {
    }
    *///?}
}
