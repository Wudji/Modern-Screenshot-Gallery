package top.wudji.modernscreenshotgallery.client;

import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import top.wudji.modernscreenshotgallery.library.Maths;
import top.wudji.modernscreenshotgallery.library.Photo;

import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

final class DeleteScreenshotsScreen extends PhotoScreen {
    private static final int TOP = 42;
    private static final int BOTTOM = 42;
    private final List<Photo> batch;
    private final List<FormattedCharSequence> lines = new ArrayList<>();
    private final Runnable afterDelete;
    private boolean deleting;
    private int scroll;

    DeleteScreenshotsScreen(Screen parent, List<Photo> batch, Runnable afterDelete) {
        super(parent, "name");
        this.batch = batch;
        this.afterDelete = afterDelete;
    }

    @Override
    protected void init() {
        lines.clear();
        for (Photo photo : batch) {
            lines.addAll(font.split(Component.literal(photo.name()), width - 48));
        }
        int y = height - 28;
        button(width / 2 - 155, y, 150, CommonComponents.GUI_YES, this::delete).active = !deleting;
        button(width / 2 + 5, y, 150, CommonComponents.GUI_NO, this::onClose).active = !deleting;
        scroll = Maths.clamp(scroll, 0, maxScroll());
    }

    private void delete() {
        deleting = true;
        rebuildWidgets();
        background(this::removeFiles, deleted -> {
            Favorites.remove(deleted);
            afterDelete.run();
        });
    }

    private List<Photo> removeFiles() throws IOException {
        List<Photo> deleted = new ArrayList<>();
        try {
            for (Photo photo : batch) {
                Files.deleteIfExists(photo.path());
                deleted.add(photo);
            }
            return deleted;
        } catch (IOException error) {
            client.execute(() -> Favorites.remove(deleted));
            throw error;
        }
    }

    @Override
    protected void failure(Exception error) {
        deleting = false;
        rebuildWidgets();
        super.failure(error);
    }

    private int maxScroll() {
        int content = lines.size() * (font.lineHeight + 3) - 3;
        return Math.max(0, content - Math.max(font.lineHeight, height - TOP - BOTTOM));
    }

    //? if >=1.21 {
    @Override
    public boolean mouseScrolled(double x, double y, double dx, double dy) {
        return scrolled(dy);
    }
    //?} else {
    /*@Override
    public boolean mouseScrolled(double x, double y, double dy) {
        return scrolled(dy);
    }
    *///?}

    private boolean scrolled(double dy) {
        scroll = Maths.clamp(scroll - (int) (dy * 18), 0, maxScroll());
        return true;
    }

    @Override
    protected void renderScreen(CompatGui gui) {
        gui.fill(0, 0, width, height, 0xcc000000);
        gui.centeredText(font, label("confirmDelete", batch.size()), width / 2, 18, -1);
        int bottom = height - BOTTOM;
        gui.enableScissor(16, TOP, width - 16, bottom);
        int step = font.lineHeight + 3;
        int y = TOP - scroll % step;
        for (int i = scroll / step; i < lines.size() && y < bottom; i++) {
            gui.centeredText(font, lines.get(i), width / 2, y, 0xffe0e0e0);
            y += step;
        }
        gui.disableScissor();
        if (maxScroll() > 0) {
            int track = bottom - TOP;
            int size = Math.max(8, track * track / (maxScroll() + track));
            int barY = TOP + (int) ((long) scroll * (track - size) / maxScroll());
            gui.fill(width - 12, barY, width - 10, barY + size, 0xffbbbbbb);
        }
        renderWidgets(gui);
    }

    @Override
    public void onClose() {
        if (!deleting) {
            super.onClose();
        }
    }
}
