package top.wudji.modernscreenshotgallery.client;

import net.minecraft.client.gui.Font;
//? if >=26.1 {
import net.minecraft.client.gui.GuiGraphicsExtractor;
//?} else {
/*import net.minecraft.client.gui.GuiGraphics;
*///?}
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.util.FormattedCharSequence;
//? if >=1.21.11 {
import net.minecraft.resources.Identifier;
//?} else {
/*import net.minecraft.resources.ResourceLocation;
*///?}
//? if >=1.21.11 && <26.4 {
/*import net.minecraft.client.renderer.RenderPipelines;
*///?}

public final class CompatGui {
    //? if >=26.1 {
    private final GuiGraphicsExtractor graphics;
    //?} else {
    /*private final GuiGraphics graphics;
    *///?}
    private final int mouseX;
    private final int mouseY;

    //? if >=26.1 {
    public CompatGui(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        this.graphics = graphics;
        this.mouseX = mouseX;
        this.mouseY = mouseY;
    }

    public GuiGraphicsExtractor raw() {
        return graphics;
    }
    //?} else {
    /*public CompatGui(GuiGraphics graphics, int mouseX, int mouseY) {
        this.graphics = graphics;
        this.mouseX = mouseX;
        this.mouseY = mouseY;
    }

    public GuiGraphics raw() {
        return graphics;
    }
    *///?}

    public int mouseX() {
        return mouseX;
    }

    public int mouseY() {
        return mouseY;
    }

    public void fill(int x1, int y1, int x2, int y2, int color) {
        graphics.fill(x1, y1, x2, y2, color);
    }

    public void outline(int x, int y, int width, int height, int color) {
        //? if >=26.1 {
        graphics.outline(x, y, width, height, color);
        //?} else {
        /*graphics.renderOutline(x, y, width, height, color);
        *///?}
    }

    public void enableScissor(int x1, int y1, int x2, int y2) {
        graphics.enableScissor(x1, y1, x2, y2);
    }

    public void disableScissor() {
        graphics.disableScissor();
    }

    public void text(Font font, String text, int x, int y, int color) {
        //? if >=26.1 {
        graphics.text(font, text, x, y, color);
        //?} else {
        /*graphics.drawString(font, text, x, y, color);
        *///?}
    }

    public void text(Font font, Component text, int x, int y, int color) {
        //? if >=26.1 {
        graphics.text(font, text, x, y, color);
        //?} else {
        /*graphics.drawString(font, text, x, y, color);
        *///?}
    }

    public void centeredText(Font font, String text, int x, int y, int color) {
        //? if >=26.1 {
        graphics.centeredText(font, text, x, y, color);
        //?} else {
        /*graphics.drawCenteredString(font, text, x, y, color);
        *///?}
    }

    public void centeredText(Font font, Component text, int x, int y, int color) {
        //? if >=26.1 {
        graphics.centeredText(font, text, x, y, color);
        //?} else {
        /*graphics.drawCenteredString(font, text, x, y, color);
        *///?}
    }

    public void centeredText(Font font, FormattedCharSequence text, int x, int y, int color) {
        //? if >=26.1 {
        graphics.centeredText(font, text, x, y, color);
        //?} else {
        /*graphics.drawCenteredString(font, text, x, y, color);
        *///?}
    }

    public void wordWrap(Font font, FormattedText text, int x, int y, int width, int color) {
        //? if >=26.1 {
        graphics.textWithWordWrap(font, text, x, y, width, color);
        //?} else {
        /*graphics.drawWordWrap(font, text, x, y, width, color);
        *///?}
    }

    public void tooltip(Font font, Component text, int x, int y) {
        //? if >=1.21.11 {
        graphics.setTooltipForNextFrame(text, x, y);
        //?} else {
        /*graphics.renderTooltip(font, text, x, y);
        *///?}
    }

    //? if >=1.21.11 {
    public void icon(Identifier sprite, Identifier texture, int x, int y, int size) {
    //?} else {
    /*public void icon(ResourceLocation sprite, ResourceLocation texture, int x, int y, int size) {
    *///?}
        //? if >=26.4 {
        graphics.blitSprite(net.minecraft.client.gui.GuiPipeline.TEXTURED, sprite, x, y, size, size);
        //?} else if >=1.21.11 {
        /*graphics.blitSprite(RenderPipelines.GUI_TEXTURED, sprite, x, y, size, size);
        *///?} else if >=1.21 {
        /*graphics.blitSprite(sprite, x, y, size, size);
        *///?} else {
        /*graphics.blit(texture, x, y, 0, 0, size, size, size, size);
        *///?}
    }
}
