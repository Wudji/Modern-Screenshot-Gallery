package top.wudji.modernscreenshotgallery.client.editor;

import net.minecraft.client.gui.components.AbstractSliderButton;
//? if >=1.21.11 {
import net.minecraft.client.input.MouseButtonEvent;
//?}
import net.minecraft.network.chat.Component;
import top.wudji.modernscreenshotgallery.library.Maths;

import java.util.function.IntConsumer;

import static top.wudji.modernscreenshotgallery.client.PhotoScreen.label;

final class AdjustmentSlider extends AbstractSliderButton {
    private final String key;
    private final int min;
    private final int max;
    private final int reset;
    private final IntConsumer change;
    //? if <1.21.11 {
    /*private long lastClickAt;
    *///?}

    AdjustmentSlider(int x, int y, int width, String key, int min, int max, int reset, int current, IntConsumer change) {
        super(x, y, width, 20, Component.empty(), (double) (current - min) / (max - min));
        this.key = key;
        this.min = min;
        this.max = max;
        this.reset = reset;
        this.change = change;
        updateMessage();
    }

    //? if >=1.21.11 {
    @Override
    public void onClick(MouseButtonEvent event, boolean twice) {
        if (twice) {
            setValue((double) (reset - min) / (max - min));
        } else {
            super.onClick(event, false);
        }
    }
    //?} else {
    /*@Override
    public void onClick(double mouseX, double mouseY) {
        long now = System.currentTimeMillis();
        if (now - lastClickAt <= 250) {
            lastClickAt = 0;
            value = Maths.clamp((double) (reset - min) / (max - min), 0.0, 1.0);
            updateMessage();
            applyValue();
        } else {
            lastClickAt = now;
            super.onClick(mouseX, mouseY);
        }
    }
    *///?}

    private int amount() {
        return min + (int) Math.round(value * (max - min));
    }

    @Override
    protected void updateMessage() {
        setMessage(Component.empty().append(label(key)).append("  " + amount()));
    }

    @Override
    protected void applyValue() {
        change.accept(amount());
    }
}
