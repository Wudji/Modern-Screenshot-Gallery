package top.wudji.modernscreenshotgallery.client.editor;

import net.minecraft.network.chat.Component;
import top.wudji.modernscreenshotgallery.client.IconButton;

final class EditorToolButton {
    private EditorToolButton() {
    }

    static IconButton create(int x, int y, String icon, Component name, Runnable action) {
        return new IconButton(x, y, 24, 20, "editor/" + icon, name, true, true, action);
    }
}
