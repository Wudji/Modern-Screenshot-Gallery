package top.wudji.modernscreenshotgallery.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import top.wudji.modernscreenshotgallery.client.editor.EditorScreen;
import top.wudji.modernscreenshotgallery.library.Images;
import top.wudji.modernscreenshotgallery.library.Photo;

import java.nio.file.Files;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.concurrent.CompletionException;

import static top.wudji.modernscreenshotgallery.ModernScreenshotGallery.LOGGER;

public final class PreviewScreen extends PhotoScreen {
    private static final int BAR_HEIGHT = 29;
    private static final DateTimeFormatter TIMESTAMP = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final long SLIDE_DURATION = 190_000_000L;
    private final List<Photo> photos;
    private final PreviewLoader loader = new PreviewLoader(WORKERS, PhotoTexture.Pixels::prepare);
    private int index;
    private int requestedIndex;
    private long waitingSince;
    private PhotoTexture texture;
    private PhotoTexture previous;
    private int direction;
    private long started;
    private long lastFrame;
    private PreviewZoom view;
    private PreviewZoom previousView;
    private boolean failed;
    private Photo loaded;
    private String dimensions = "";
    private Component details;
    private boolean info;
    private boolean renaming;
    private String newName;
    private int requestedDirection;

    public PreviewScreen(Screen parent, List<Photo> photos, int index) {
        super(parent, "name");
        this.photos = photos;
        this.index = index;
    }

    private Photo photo() {
        return loaded != null ? loaded : photos.get(index);
    }

    @Override
    public void added() {
        load(index, 0);
    }

    private void load(int target, int delta) {
        requestedIndex = target;
        requestedDirection = delta;
        waitingSince = System.nanoTime();
        failed = false;
        loader.load(photos.get(target).path());
    }

    private void updatePreview(long now) {
        if (previous != null && now - started >= SLIDE_DURATION) {
            releasePrevious();
        }
        // Finish the current slide without jumping, even when several inputs arrive in one frame.
        if (previous != null || waitingSince == 0) {
            return;
        }
        PreviewLoader.Frame frame;
        try {
            frame = loader.poll();
        } catch (CompletionException error) {
            waitingSince = 0;
            LOGGER.warn("Cannot preview {}", photos.get(requestedIndex).path(), error.getCause());
            failed = texture == null;
            if (!failed) {
                notice(label("missing"));
            }
            return;
        }
        if (frame == null) {
            return;
        }
        waitingSince = 0;
        display(frame, now);
    }

    private void display(PreviewLoader.Frame frame, long now) {
        // Commit the image, caption and file actions together once the new pixels are ready.
        previous = texture;
        previousView = view;
        var pixels = frame.pixels();
        texture = new PhotoTexture(pixels);
        direction = requestedDirection;
        lastFrame = now;
        started = now;
        if (view == null || requestedIndex != index) {
            view = new PreviewZoom(pixels.width(), pixels.height());
            if (previous == null) {
                view.open();
            }
        }
        view.resize(width, height - 2 * BAR_HEIGHT);
        loaded = frame.photo();
        dimensions = pixels.width() + " × " + pixels.height();
        String metadata = loaded.info().describe();
        String summary = "%s · %.2f MiB · %s".formatted(dimensions, loaded.bytes() / 1048576.0,
                TIMESTAMP.format(loaded.taken()));
        details = Component.literal(metadata.isBlank() ? summary : summary + "\n" + metadata);
        index = requestedIndex;
        if (direction != 0) {
            rebuildWidgets();
        }
        if (photos.size() > 1) {
            int neighbor = Math.floorMod(index + (direction < 0 ? -1 : 1), photos.size());
            loader.prefetch(photos.get(neighbor).path());
        }
    }

    @Override
    protected void init() {
        if (previous != null) {
            previousView.resize(width, height - 2 * BAR_HEIGHT);
        }
        if (view != null) {
            view.resize(width, height - 2 * BAR_HEIGHT);
        }
        if (renaming) {
            field(7, 6, width - 120, "rename", newName, value -> newName = value);
            button(width - 109, 5, 50, label("save"), this::rename);
            button(width - 56, 5, 50, label("cancel"), () -> {
                renaming = false;
                rebuildWidgets();
            });
            return;
        }
        icon(width - 29, 5, "gallery/done", CommonComponents.GUI_DONE, this::onClose);
        icon(5, 5, "editor/reset", label("reset"), this::reset);
        if (photos.size() > 1) {
            button(5, height / 2 - 10, 20, Component.literal("<"), () -> change(-1));
            button(width - 25, height / 2 - 10, 20, Component.literal(">"), () -> change(1));
        }
        int left = (width - 166) / 2;
        int y = height - 25;
        icon(left, y, "editor/copy", label("copy"), this::copyPhoto);
        icon(left + 26, y, "preview/edit", label("edit"), this::editPhoto);
        icon(left + 58, y, "preview/info", label("info"), () -> info = !info);
        boolean favorite = Favorites.contains(photo().name());
        icon(left + 84, y, favorite ? "gallery/favorites" : "preview/star",
                label(favorite ? "unfavorite" : "favorite"), () -> {
                    Favorites.toggle(photo().name());
                    rebuildWidgets();
                });
        icon(left + 110, y, "preview/rename", label("rename"), this::startRename);
        icon(left + 142, y, "gallery/delete", label("delete"), this::delete);
    }

    private void icon(int x, int y, String sprite, Component name, Runnable action) {
        addRenderableWidget(new IconButton(x, y, 24, 20, sprite, name, true, true, action));
    }

    public void editPhoto() {
        McCompat.setScreen(client, new EditorScreen(this, photo()));
    }

    public void copyPhoto() {
        Photo current = photo();
        copy(() -> Images.read(current.path(), Integer.MAX_VALUE));
    }

    void startRename() {
        if (requestedIndex != index) {
            cancelNavigation();
        }
        newName = photo().stem();
        renaming = true;
        rebuildWidgets();
    }

    private void rename() {
        Photo current = photo();
        String title = newName;
        background(() -> current.rename(title), target -> {
            Favorites.replaced(current.name(), target.getFileName().toString());
            onClose();
        });
    }

    private void delete() {
        Photo current = photo();
        McCompat.setScreen(client, new ConfirmScreen(yes -> {
            McCompat.setScreen(client, this);
            if (yes) {
                background(() -> Files.deleteIfExists(current.path()), deleted -> {
                    Favorites.replaced(current.name(), null);
                    onClose();
                });
            }
        }, label("confirmDelete", 1), Component.literal(current.name())));
    }

    private void change(int delta) {
        if (photos.size() < 2) {
            return;
        }
        int target = Math.floorMod(requestedIndex + delta, photos.size());
        if (target == index && texture != null) {
            cancelNavigation();
        } else {
            load(target, delta);
        }
    }

    private void cancelNavigation() {
        loader.clear();
        requestedIndex = index;
        waitingSince = 0;
    }

    private void reset() {
        if (view != null) {
            view.reset();
        }
    }

    @Override
    protected void renderScreen(CompatGui gui) {
        long now = System.nanoTime();
        updatePreview(now);
        if (texture != null) {
            view.advance(now - lastFrame);
            lastFrame = now;
        }
        gui.fill(0, 0, width, height, 0xcc000000);
        if (!renaming) {
            long percent = view == null ? 100 : Math.round(view.scale() * 100);
            String caption = photo().name() + "  " + dimensions + "  " + percent + "%";
            gui.centeredText(font, font.plainSubstrByWidth(caption, width - 70), width / 2, 11, -1);
        }
        gui.enableScissor(0, BAR_HEIGHT, width, height - BAR_HEIGHT);
        drawImages(gui, now);
        if (waitingSince != 0 && now - waitingSince > 350_000_000L) {
            int active = (int) ((now - waitingSince) / 160_000_000L % 3);
            for (int i = 0; i < 3; i++) {
                int x = width / 2 - 6 + i * 5;
                gui.fill(x, height - BAR_HEIGHT - 8, x + 3, height - BAR_HEIGHT - 5, i == active ? -1 : 0x80909090);
            }
        }
        if (info && details != null) {
            int w = Math.min(285, width - 30);
            gui.fill(8, 36, w + 20, 48 + font.wordWrapHeight(details, w), 0xd0101010);
            gui.wordWrap(font, details, 14, 42, w, -1);
        }
        gui.disableScissor();
        renderWidgets(gui);
    }

    private void drawImages(CompatGui gui, long now) {
        if (texture == null) {
            if (failed) {
                gui.centeredText(font, label("missing"), width / 2, height / 2 - 4, -1);
            }
            return;
        }
        double centerX = width / 2.0;
        double centerY = height / 2.0;
        if (previous == null) {
            texture.drawPreview(gui, view, centerX, centerY);
            return;
        }
        double remaining = 1 - (double) (now - started) / SLIDE_DURATION;
        double offset = direction * remaining * remaining * remaining * width;
        int edge = (int) Math.round(direction > 0 ? offset : width + offset);
        // Clip both photos at their shared edge, including a zoomed outgoing photo.
        gui.enableScissor(direction > 0 ? 0 : edge, BAR_HEIGHT, direction > 0 ? edge : width, height - BAR_HEIGHT);
        previous.drawPreview(gui, previousView, centerX + offset - direction * width, centerY);
        gui.disableScissor();
        gui.enableScissor(direction > 0 ? edge : 0, BAR_HEIGHT, direction > 0 ? width : edge, height - BAR_HEIGHT);
        texture.drawPreview(gui, view, centerX + offset, centerY);
        gui.disableScissor();
    }

    private void releasePrevious() {
        if (previous != null) {
            previous.close();
            previous = null;
            previousView = null;
        }
    }

    @Override
    protected boolean afterPointerDown(double x, double y, int button, boolean twice) {
        if (twice) {
            reset();
        }
        return true;
    }

    @Override
    protected boolean pointerDrag(double x, double y, int button, double dx, double dy) {
        if (!renaming && texture != null && button == 0) {
            view.drag(dx, dy);
            return true;
        }
        return false;
    }

    //? if >=1.21 {
    @Override
    public boolean mouseScrolled(double x, double y, double dx, double dy) {
        return scrolled(x, y, dy);
    }
    //?} else {
    /*@Override
    public boolean mouseScrolled(double x, double y, double dy) {
        return scrolled(x, y, dy);
    }
    *///?}

    private boolean scrolled(double x, double y, double dy) {
        if (renaming || texture == null || dy == 0 || y < BAR_HEIGHT || y >= height - BAR_HEIGHT) {
            return false;
        }
        view.scroll(x - width / 2.0, y - height / 2.0, dy);
        return true;
    }

    @Override
    protected boolean keyDown(int key, int modifiers) {
        if (!renaming && (key == InputConstants.KEY_LEFT || key == InputConstants.KEY_RIGHT)) {
            change(key == InputConstants.KEY_LEFT ? -1 : 1);
            return true;
        }
        return false;
    }

    @Override
    public void removed() {
        cancelNavigation();
        releasePrevious();
        if (texture != null) {
            texture.close();
            texture = null;
        }
    }
}
