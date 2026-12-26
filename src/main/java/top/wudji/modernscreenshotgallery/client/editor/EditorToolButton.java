package top.wudji.modernscreenshotgallery.client.editor;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import static top.wudji.modernscreenshotgallery.ModernScreenshotGallery.MOD_ID;

final class EditorToolButton extends Button {
    private final Identifier sprite;

    EditorToolButton(int x, int y, String icon, Component name, Runnable action) {
        super(x, y, 24, 20, name, button -> action.run(), DEFAULT_NARRATION);
        sprite = Identifier.fromNamespaceAndPath(MOD_ID, "editor/" + icon);
        setTooltip(Tooltip.create(name));
    }

    @Override
    protected void extractContents(GuiGraphicsExtractor graphics) {
        extractDefaultSprite(graphics);
        graphics.blitSprite(GuiPipeline.TEXTURED, sprite, getX() + 4, getY() + 2, 16, 16);
    }
}
