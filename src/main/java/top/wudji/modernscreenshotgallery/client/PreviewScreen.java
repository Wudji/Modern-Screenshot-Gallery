package top.wudji.modernscreenshotgallery.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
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
        view.resize(width, height - 78);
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
            previousView.resize(width, height - 78);
        }
        if (view != null) {
            view.resize(width, height - 78);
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
        button(width - 64, 5, 59, CommonComponents.GUI_DONE, this::onClose);
        button(5, 5, 55, label("reset"), this::reset);
        if (photos.size() > 1) {
            button(5, height / 2 - 10, 20, Component.literal("<"), () -> change(-1));
            button(width - 25, height / 2 - 10, 20, Component.literal(">"), () -> change(1));
        }
        button(width / 2 - 69, height - 46, 66, label("copy"), this::copyPhoto);
        button(width / 2 + 3, height - 46, 66, label("edit"), this::editPhoto);
        int step = Math.min(92, (width - 8) / 4);
        int left = (width - 4 * step) / 2;
        int y = height - 24;
        button(left, y, step - 2, label("info"), () -> info = !info);
        button(left + step, y, step - 2, label(Favorites.contains(photo().name()) ? "unfavorite" : "favorite"), () -> {
            Favorites.toggle(photo().name());
            rebuildWidgets();
        });
        button(left + 2 * step, y, step - 2, label("rename"), this::startRename);
        button(left + 3 * step, y, step - 2, label("delete"), this::delete);
    }

    public void editPhoto() {
        minecraft.gui.setScreen(new EditorScreen(this, photo()));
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
        minecraft.gui.setScreen(new ConfirmScreen(yes -> {
            minecraft.gui.setScreen(this);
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
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        long now = System.nanoTime();
        updatePreview(now);
        if (texture != null) {
            view.advance(now - lastFrame);
            lastFrame = now;
        }
        graphics.fill(0, 0, width, height, 0xcc000000);
        if (!renaming) {
            long percent = view == null ? 100 : Math.round(view.scale() * 100);
            String caption = photo().name() + "  " + dimensions + "  " + percent + "%";
            graphics.centeredText(font, font.plainSubstrByWidth(caption, width - 138), width / 2, 11, -1);
        }
        graphics.enableScissor(0, 29, width, height - 49);
        drawImages(graphics, now);
        if (waitingSince != 0 && now - waitingSince > 350_000_000L) {
            int active = (int) ((now - waitingSince) / 160_000_000L % 3);
            for (int i = 0; i < 3; i++) {
                int x = width / 2 - 6 + i * 5;
                graphics.fill(x, height - 57, x + 3, height - 54, i == active ? -1 : 0x80909090);
            }
        }
        if (info && details != null) {
            int w = Math.min(285, width - 30);
            graphics.fill(8, 36, w + 20, 48 + font.wordWrapHeight(details, w), 0xd0101010);
            graphics.textWithWordWrap(font, details, 14, 42, w, -1);
        }
        graphics.disableScissor();
        super.extractRenderState(graphics);
    }

    private void drawImages(GuiGraphicsExtractor graphics, long now) {
        if (texture == null) {
            if (failed) {
                graphics.centeredText(font, label("missing"), width / 2, height / 2 - 10, -1);
            }
            return;
        }
        double centerX = width / 2.0;
        double centerY = height / 2.0 - 10;
        if (previous == null) {
            texture.drawPreview(graphics, view, centerX, centerY);
            return;
        }
        double remaining = 1 - (double) (now - started) / SLIDE_DURATION;
        double offset = direction * remaining * remaining * remaining * width;
        int edge = (int) Math.round(direction > 0 ? offset : width + offset);
        // Clip both photos at their shared edge, including a zoomed outgoing photo.
        graphics.enableScissor(direction > 0 ? 0 : edge, 29, direction > 0 ? edge : width, height - 49);
        previous.drawPreview(graphics, previousView, centerX + offset - direction * width, centerY);
        graphics.disableScissor();
        graphics.enableScissor(direction > 0 ? edge : 0, 29, direction > 0 ? width : edge, height - 49);
        texture.drawPreview(graphics, view, centerX + offset, centerY);
        graphics.disableScissor();
    }

    private void releasePrevious() {
        if (previous != null) {
            previous.close();
            previous = null;
            previousView = null;
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean twice) {
        if (super.mouseClicked(event, twice)) {
            return true;
        }
        if (twice) {
            reset();
        }
        return true;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (!renaming && texture != null && event.isLeftMouse()) {
            view.drag(dx, dy);
            return true;
        }
        return super.mouseDragged(event, dx, dy);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double dx, double dy) {
        if (renaming || texture == null || dy == 0 || y < 29 || y >= height - 49) {
            return false;
        }
        view.scroll(x - width / 2.0, y - height / 2.0 + 10, dy);
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (!renaming && (event.isLeft() || event.isRight())) {
            change(event.isLeft() ? -1 : 1);
            return true;
        }
        return super.keyPressed(event);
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
