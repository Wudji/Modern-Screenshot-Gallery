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
import java.util.List;

public final class PreviewScreen extends PhotoScreen {
    private final List<Photo> photos;
    private int index;
    private PhotoTexture texture;
    private PhotoTexture previous;
    private int direction;
    private long started;
    private long lastFrame;
    private PreviewZoom view;
    private boolean failed;
    private Photo loaded;
    private volatile int requested;
    private String dimensions = "";
    private boolean info;
    private boolean renaming;
    private String newName;
    private int generation;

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
        Photo current = photo();
        int request = ++generation;
        requested = request;
        failed = false;
        background(() -> {
            if (requested != request) {
                return null;
            }
            return Photo.load(current.path());
        }, result -> {
            if (request == generation && result != null) {
                loaded = result;
            }
        });
        background(() -> {
            if (requested != request) {
                return null;
            }
            var image = Images.read(current.path(), 8192);
            return requested == request ? PhotoTexture.Pixels.prepare(image) : null;
        }, image -> {
            if (request == generation && image != null) {
                dimensions = image.width() + " × " + image.height();
                started = System.nanoTime();
                lastFrame = started;
                texture = new PhotoTexture(image);
                if (view == null) {
                    view = new PreviewZoom(image.width(), image.height());
                    if (direction == 0) {
                        view.open();
                    }
                }
                view.resize(width, height - 78);
            }
        });
    }

    @Override
    protected void init() {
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
        if (texture != null) {
            releasePrevious();
            previous = texture;
            texture = null;
        }
        direction = delta;
        loaded = null;
        view = null;
        index = Math.floorMod(index + delta, photos.size());
        dimensions = "";
        added();
        rebuildWidgets();
    }

    private void reset() {
        if (view != null) {
            view.reset();
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        long now = System.nanoTime();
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
        if (info) {
            String details = "%s · %.2f MiB · %s%n%s".formatted(dimensions, photo().bytes() / 1048576.0,
                    photo().taken().withNano(0), photo().info().describe());
            Component text = Component.literal(details);
            int w = Math.min(285, width - 30);
            graphics.fill(8, 36, w + 20, 48 + font.wordWrapHeight(text, w), 0xd0101010);
            graphics.textWithWordWrap(font, text, 14, 42, w, -1);
        }
        graphics.disableScissor();
        super.extractRenderState(graphics);
    }

    private void drawImages(GuiGraphicsExtractor graphics, long now) {
        int centerX = width / 2;
        int centerY = height / 2 - 10;
        int available = height - 78;
        if (texture == null) {
            if (previous != null && !failed) {
                previous.draw(graphics, centerX, centerY, width, available);
            }
            graphics.centeredText(font, label(failed ? "missing" : "loading"), centerX, centerY, -1);
            return;
        }
        double slide = 0;
        if (started != 0) {
            double remaining = Math.max(0, 1 - (now - started) / 190_000_000.0);
            slide = remaining * remaining * remaining;
            if (slide == 0) {
                releasePrevious();
                started = 0;
            }
        }
        if (previous != null) {
            previous.draw(graphics, centerX + (int) (direction * (slide - 1) * width), centerY, width, available);
        }
        texture.drawPreview(graphics, view, width / 2.0 + direction * slide * width, height / 2.0 - 10);
    }

    private void releasePrevious() {
        if (previous != null) {
            previous.close();
            previous = null;
        }
    }

    @Override
    protected void failure(Exception error) {
        failed = true;
        releasePrevious();
        super.failure(error);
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
        requested = -1;
        direction = 0;
        releasePrevious();
        if (texture != null) {
            texture.close();
            texture = null;
        }
    }
}
