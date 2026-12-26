package top.wudji.modernscreenshotgallery.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import top.wudji.modernscreenshotgallery.client.config.ConfigScreen;
import top.wudji.modernscreenshotgallery.client.config.GalleryConfig;
import top.wudji.modernscreenshotgallery.client.editor.EditorScreen;
import top.wudji.modernscreenshotgallery.library.Images;
import top.wudji.modernscreenshotgallery.library.Maths;
import top.wudji.modernscreenshotgallery.library.Photo;

import java.nio.file.Files;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Future;

public final class GalleryScreen extends PhotoScreen {
    private static final int TOP = 30;
    private static final int RANGE_WIDTH = 124;
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy.MM.dd HH:mm");
    private static final GalleryFilter.Sort[] SORTS = GalleryFilter.Sort.values();
    private final Map<Photo, String> dates = new HashMap<>();
    private Future<?> filtering;
    private int filterId;
    private final Set<Photo> selected = new HashSet<>();
    private List<Photo> photos = List.of();
    private List<Photo> matches = List.of();
    private Thumbnails thumbnails;
    private GalleryFilter.Range range = GalleryFilter.Range.ALL_TIME;
    private final List<Button> menu = new ArrayList<>();
    private Button deleteButton;
    private boolean loading;
    private boolean selecting;
    private DragSelection drag;
    private double dragX;
    private double dragY;
    private long lastDragFrame;
    private int sort;
    private int scroll;
    private int scrollTarget;
    private long lastScrollFrame;
    private boolean columnsChanged;
    private int generation;
    private int columns;
    private int cellWidth;
    private int rowHeight;

    public GalleryScreen(Screen parent) {
        super(parent, "name");
    }

    @Override
    public void added() {
        refresh();
    }

    private void refresh() {
        if (thumbnails != null) {
            thumbnails.close();
        }
        thumbnails = new Thumbnails();
        loading = true;
        int request = ++generation;
        background(() -> Photo.scan(folder), result -> {
            if (request == generation) {
                photos = result;
                dates.clear();
                filter();
            }
        });
    }

    @Override
    protected void failure(Exception error) {
        loading = false;
        super.failure(error);
    }

    @Override
    protected void init() {
        drag = null;
        menu.clear();
        int right = width - 6;
        addRenderableWidget(new IconButton(6, 5, RANGE_WIDTH, 20, "gallery/calendar",
                label(key(range)), false, false, this::openRanges));
        String order = key(SORTS[sort]);
        icon(right - 102, 5, 24, order, label("sortHint", label(order)), () -> {
            sort = (sort + 1) % SORTS.length;
            resetFilter();
        });
        icon(right - 76, 5, 24, "refresh", label("refresh"), this::refresh);
        icon(right - 50, 5, 24, "folder", label("folder"), () -> McCompat.openPath(folder));
        icon(right - 24, 5, 24, "settings", label("settings"), () -> McCompat.setScreen(client, new ConfigScreen(this)));

        int y = height - 25;
        icon(6, y, 20, "minus", label("fewerColumns"), () -> resizeGrid(-1));
        icon(46, y, 20, "plus", label("moreColumns"), () -> resizeGrid(1));
        String selection = selecting ? "cancel" : "select";
        icon(72, y, 24, selection, label(selection), () -> {
            selecting = !selecting;
            selected.clear();
            rebuildWidgets();
        });
        if (selecting) {
            deleteButton = icon(98, y, 24, "delete", label("delete"), this::deleteSelected);
            updateSelection();
        }
        icon(right - 24, y, 24, "done", CommonComponents.GUI_DONE, this::onClose);
        columns = GalleryConfig.COLUMNS.get();
        cellWidth = (width - 16) / columns;
        int maxRows = GalleryConfig.LIMIT.get() / columns - 1;
        rowHeight = Math.max((cellWidth - 6) * 9 / 16 + 26, Maths.ceilDiv(height - 2 * TOP, maxRows));
        scroll = Math.min(scroll, maxScroll());
        scrollTarget = scroll;
    }

    private Button icon(int x, int y, int width, String sprite, Component name, Runnable action) {
        return addRenderableWidget(new IconButton(x, y, width, 20, "gallery/" + sprite, name, true, true, action));
    }

    private static String key(Enum<?> value) {
        return value.name().toLowerCase(Locale.ROOT);
    }

    private void openRanges() {
        if (!menu.isEmpty()) {
            closeMenu();
            return;
        }
        int y = TOP - 2;
        for (var choice : GalleryFilter.Range.values()) {
            var text = label(key(choice));
            menu.add(button(6, y, RANGE_WIDTH, choice == range ? McCompat.colored(text, 0xffff55) : text, () -> {
                range = choice;
                resetFilter();
            }));
            y += 21;
        }
    }

    private void resetFilter() {
        scroll = 0;
        scrollTarget = 0;
        filter();
        rebuildWidgets();
    }

    private void filter() {
        if (filtering != null) {
            filtering.cancel(true);
        }
        int request = ++filterId;
        var filter = new GalleryFilter(range, SORTS[sort]);
        List<Photo> source = photos;
        Set<String> favorites = filter.sort() == GalleryFilter.Sort.FAVORITES ? Favorites.snapshot() : Set.of();
        filtering = WORKERS.submit(() -> {
            var results = filter.apply(source, LocalDate.now(), favorites);
            client.execute(() -> {
                if (request == filterId && McCompat.currentScreen(client) == this) {
                    showMatches(results);
                }
            });
        });
    }

    private void showMatches(List<Photo> results) {
        drag = null;
        loading = false;
        matches = results;
        if (!selected.isEmpty()) {
            selected.retainAll(new HashSet<>(matches));
            updateSelection();
        }
        scroll = Math.min(scroll, maxScroll());
        scrollTarget = scroll;
    }

    private void updateSelection() {
        boolean enabled = !selected.isEmpty();
        deleteButton.active = enabled;
        deleteButton.setAlpha(enabled ? 1 : .4f);
    }

    private int maxScroll() {
        return Math.max(0, Maths.ceilDiv(matches.size(), columns) * rowHeight - (height - TOP * 2));
    }

    private void resizeGrid(int delta) {
        int first = scroll / rowHeight * columns;
        int next = Maths.clamp(columns + delta, 2, 8);
        if (next == columns) {
            return;
        }
        GalleryConfig.COLUMNS.set(next);
        columnsChanged = true;
        rebuildWidgets();
        scroll = Math.min(maxScroll(), first / columns * rowHeight);
        scrollTarget = scroll;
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
        closeMenu();
        if (McCompat.hasControlDown(client)) {
            resizeGrid(dy > 0 ? -1 : 1);
        } else {
            if (drag != null) {
                dragX = x;
                dragY = y;
                if (lastDragFrame == 0) {
                    lastDragFrame = System.nanoTime();
                }
            }
            if (scroll == scrollTarget) {
                lastScrollFrame = System.nanoTime();
            }
            scrollTarget = Maths.clamp(scrollTarget - (int) (dy * Math.max(18, rowHeight / 3)), 0, maxScroll());
        }
        return true;
    }

    @Override
    protected void renderScreen(CompatGui gui) {
        if (drag != null && !client.isWindowActive()) {
            drag = null;
        }
        if (scroll != scrollTarget) {
            long now = System.nanoTime();
            double distance = (scrollTarget - scroll) * (1 - Math.exp((lastScrollFrame - now) / 55_000_000.0));
            scroll += (int) Math.copySign(Math.ceil(Math.abs(distance)), distance);
            lastScrollFrame = now;
        }
        if (drag != null && lastDragFrame != 0) {
            long now = System.nanoTime();
            int delta = drag.scrollStep((int) dragY - TOP, height - 2 * TOP, now - lastDragFrame);
            lastDragFrame = now;
            if (delta != 0) {
                scroll = Maths.clamp(scroll + delta, 0, maxScroll());
                scrollTarget = scroll;
            }
            updateDragSelection();
        }
        int bottom = height - TOP;
        gui.fill(5, TOP - 2, width - 5, bottom + 2, 0xba050507);
        gui.centeredText(font, String.valueOf(columns), 36, height - 19, -1);
        if (selecting) {
            gui.text(font, label("selected", selected.size()), 128, height - 19, -1);
        } else {
            gui.centeredText(font, label("count", matches.size()), width / 2, height - 19, -1);
        }
        if (matches.isEmpty()) {
            gui.centeredText(font, label(loading ? "loading" : "empty"), width / 2, height / 2, -1);
        }
        int rows = Maths.ceilDiv(bottom - TOP + scroll % rowHeight, rowHeight);
        thumbnails.beginFrame();
        gui.enableScissor(5, TOP, width - 5, bottom);
        int start = scroll / rowHeight * columns;
        for (int i = start; i < Math.min(matches.size(), start + rows * columns); i++) {
            int x = 8 + i % columns * cellWidth;
            int y = TOP + i / columns * rowHeight - scroll;
            drawPhoto(gui, matches.get(i), x, y);
        }
        gui.disableScissor();
        if (maxScroll() > 0) {
            int track = bottom - TOP;
            int size = Math.max(8, track * track / (maxScroll() + track));
            int y = TOP + (int) ((long) scroll * (track - size) / maxScroll());
            gui.fill(width - 7, y, width - 5, y + size, 0xffbbbbbb);
        }
        renderWidgets(gui);
        int x = 6 + RANGE_WIDTH - 11;
        for (int row = 0; row < 3; row++) {
            gui.fill(x + row, 14 + row, x + 5 - row, 15 + row, -1);
        }
    }

    private void drawPhoto(CompatGui gui, Photo photo, int x, int y) {
        int center = x + cellWidth / 2;
        int h = rowHeight - 26;
        boolean hover = gui.mouseX() >= x && gui.mouseX() < x + cellWidth
                && gui.mouseY() >= Math.max(TOP, y) && gui.mouseY() < Math.min(height - TOP, y + rowHeight);
        gui.fill(x + 2, y + 2, x + cellWidth - 2, y + h + 4, 0xff151515);
        PhotoTexture texture = thumbnails.get(photo);
        if (texture != null) {
            texture.draw(gui, center, y + 3 + h / 2, cellWidth - 6, h);
        } else {
            gui.centeredText(font, thumbnails.failed(photo) ? "!" : "…", center, y + h / 2, 0xffaaaaaa);
        }
        if (hover || selected.contains(photo)) {
            gui.outline(x + 1, y + 1, cellWidth - 2, h + 4, selected.contains(photo) ? 0xffffce50 : -1);
        }
        if (hover || Favorites.contains(photo.name())) {
            gui.fill(x + cellWidth - 16, y + 3, x + cellWidth - 3, y + 16, 0x99000000);
            gui.centeredText(font, Favorites.contains(photo.name()) ? "★" : "☆", x + cellWidth - 10, y + 6, 0xffffd559);
        }
        gui.centeredText(font, font.plainSubstrByWidth(photo.name(), cellWidth - 5), center, y + h + 6, -1);
        String date = dates.computeIfAbsent(photo, key -> DATE.format(key.taken()));
        if (font.width(date) < cellWidth - 4) {
            gui.centeredText(font, date, center, y + h + 16, 0xffaaaaaa);
        }
        if (hover && menu.isEmpty() && drag == null) {
            gui.tooltip(font, Component.literal(photo.name() + " · " + date), gui.mouseX(), gui.mouseY());
        }
    }

    @Override
    protected boolean pointerDown(double mouseX, double mouseY, int button, boolean twice) {
        drag = null;
        if (!menu.isEmpty()) {
            if (menu.stream().anyMatch(item -> item.isMouseOver(mouseX, mouseY))) {
                return false;
            }
            closeMenu();
            return true;
        }
        scrollTarget = scroll;
        int x = (int) mouseX - 8;
        int y = (int) mouseY - TOP + scroll;
        if (x < 0 || x >= cellWidth * columns || mouseY < TOP || mouseY >= height - TOP) {
            return false;
        }
        int index = y / rowHeight * columns + x / cellWidth;
        if (index >= matches.size()) {
            return true;
        }
        Photo photo = matches.get(index);
        if (selecting) {
            if (button != InputConstants.MOUSE_BUTTON_LEFT) {
                return true;
            }
            McCompat.clearFocus(this);
            drag = new DragSelection(matches, selected, index);
            dragX = mouseX;
            dragY = mouseY;
            lastDragFrame = 0;
            updateSelection();
        } else if (button == InputConstants.MOUSE_BUTTON_RIGHT) {
            openMenu(photo, (int) mouseX, (int) mouseY);
        } else if (button != InputConstants.MOUSE_BUTTON_LEFT) {
            return false;
        } else if (x % cellWidth >= cellWidth - 17 && y % rowHeight < 18) {
            Favorites.toggle(photo.name());
            filter();
        } else {
            McCompat.setScreen(client, new PreviewScreen(this, matches, index));
        }
        return true;
    }

    @Override
    protected boolean pointerDrag(double x, double y, int button, double dx, double dy) {
        if (drag == null || button != InputConstants.MOUSE_BUTTON_LEFT) {
            return false;
        }
        moveDrag(x, y);
        return true;
    }

    @Override
    protected boolean pointerUp(double x, double y, int button) {
        if (drag == null || button != InputConstants.MOUSE_BUTTON_LEFT) {
            return false;
        }
        moveDrag(x, y);
        drag = null;
        return true;
    }

    private void moveDrag(double x, double y) {
        if (lastDragFrame == 0) {
            if (Math.abs(x - dragX) < 3 && Math.abs(y - dragY) < 3) {
                return;
            }
            lastDragFrame = System.nanoTime();
        }
        dragX = x;
        dragY = y;
        updateDragSelection();
    }

    private void updateDragSelection() {
        if (matches.isEmpty() || height <= TOP * 2 || cellWidth <= 0 || rowHeight <= 0) {
            return;
        }
        int column = Maths.clamp(Math.floorDiv((int) dragX - 8, cellWidth), 0, columns - 1);
        int y = Maths.clamp((int) dragY, TOP, height - TOP - 1);
        int row = (y - TOP + scroll) / rowHeight;
        int index = Maths.clamp(row * columns + column, 0, matches.size() - 1);
        if (drag.extendTo(index)) {
            updateSelection();
        }
    }

    private void openMenu(Photo photo, int mouseX, int mouseY) {
        int x = Math.min(width - 104, mouseX);
        int y = Math.min(height - 117, mouseY);
        menu.add(button(x, y, 100, label("copy"), () -> {
            closeMenu();
            copy(() -> Images.read(photo.path(), Integer.MAX_VALUE));
        }));
        menu.add(button(x, y + 21, 100, label("edit"), () -> McCompat.setScreen(client, new EditorScreen(this, photo))));
        menu.add(button(x, y + 42, 100, label("rename"), () -> {
            var preview = new PreviewScreen(this, List.of(photo), 0);
            McCompat.setScreen(client, preview);
            preview.startRename();
        }));
        menu.add(button(x, y + 63, 100, label("delete"), () -> confirmDelete(List.of(photo))));
    }

    private void closeMenu() {
        if (!menu.isEmpty()) {
            menu.forEach(this::removeWidget);
            menu.clear();
        }
    }

    @Override
    protected boolean keyDown(int key, int modifiers) {
        if (!menu.isEmpty() && key == InputConstants.KEY_ESCAPE) {
            closeMenu();
            return true;
        }
        return false;
    }

    private void deleteSelected() {
        confirmDelete(matches.stream().filter(selected::contains).toList());
    }

    private void confirmDelete(List<Photo> batch) {
        McCompat.setScreen(client, new DeleteScreenshotsScreen(this, batch, yes -> {
            McCompat.setScreen(client, this);
            if (yes) {
                background(() -> {
                    for (Photo photo : batch) {
                        Files.delete(photo.path());
                    }
                    return batch;
                }, deleted -> {
                    Favorites.remove(deleted);
                    selected.clear();
                    selecting = false;
                    rebuildWidgets();
                    refresh();
                });
            }
        }));
    }

    @Override
    public void removed() {
        drag = null;
        if (columnsChanged) {
            GalleryConfig.SPEC.save();
            columnsChanged = false;
        }
        filterId++;
        if (filtering != null) {
            filtering.cancel(true);
        }
        thumbnails.close();
    }
}
