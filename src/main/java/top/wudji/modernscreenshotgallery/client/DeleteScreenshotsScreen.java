package top.wudji.modernscreenshotgallery.client;

import it.unimi.dsi.fastutil.booleans.BooleanConsumer;
import net.minecraft.client.gui.components.MultiLineTextWidget;
import net.minecraft.client.gui.components.ScrollableLayout;
import net.minecraft.client.gui.layouts.LayoutElement;
import net.minecraft.client.gui.layouts.LinearLayout;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.network.chat.Component;
import top.wudji.modernscreenshotgallery.library.Photo;

import java.util.List;
import java.util.stream.Collectors;

final class DeleteScreenshotsScreen extends ConfirmScreen {
    private final LinearLayout rows = LinearLayout.vertical().spacing(3);
    private final ScrollableLayout files = new ScrollableLayout(minecraft, rows, 0);

    DeleteScreenshotsScreen(List<Photo> batch, BooleanConsumer callback) {
        super(callback, PhotoScreen.label("confirmDelete", batch.size()),
                Component.literal(batch.stream().map(Photo::name).collect(Collectors.joining("\n"))));
        rows.defaultCellSetting().alignHorizontallyCenter();
        for (Photo photo : batch) {
            rows.addChild(new MultiLineTextWidget(Component.literal(photo.name()), font).setCentered(true));
        }
    }

    @Override
    protected LayoutElement addMessage() {
        return files;
    }

    @Override
    protected void repositionElements() {
        rows.visitWidgets(widget -> {
            if (widget instanceof MultiLineTextWidget name) {
                name.setMaxWidth(width - 50);
            }
        });
        rows.arrangeElements();
        files.setMaxHeight(Math.max(font.lineHeight, height - 90));
        super.repositionElements();
    }
}
