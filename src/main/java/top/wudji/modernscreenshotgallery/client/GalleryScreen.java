package top.wudji.modernscreenshotgallery.client;

import com.mojang.blaze3d.Blaze3D;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.SpriteIconButton;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import top.wudji.modernscreenshotgallery.client.config.ConfigScreen;
import top.wudji.modernscreenshotgallery.client.config.GalleryConfig;
import top.wudji.modernscreenshotgallery.client.editor.EditorScreen;
import top.wudji.modernscreenshotgallery.library.Images;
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

import static top.wudji.modernscreenshotgallery.ModernScreenshotGallery.MOD_ID;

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
        addRenderableWidget(SpriteIconButton.builder(label(key(range)), button -> openRanges(), false)
                .bounds(6, 5, RANGE_WIDTH, 20)
                .sprite(Identifier.fromNamespaceAndPath(MOD_ID, "gallery/calendar"), 16, 16)
                .build());
        String order = key(SORTS[sort]);
        icon(right - 102, 5, 24, order, label("sortHint", label(order)), () -> {
            sort = (sort + 1) % SORTS.length;
            resetFilter();
        });
        icon(right - 76, 5, 24, "refresh", label("refresh"), this::refresh);
        icon(right - 50, 5, 24, "folder", label("folder"), () -> Blaze3D.openPath(folder));
        icon(right - 24, 5, 24, "settings", label("settings"), () -> minecraft.gui.setScreen(new ConfigScreen(this)));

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
        rowHeight = Math.max((cellWidth - 6) * 9 / 16 + 26, Math.ceilDiv(height - 2 * TOP, maxRows));
        scroll = Math.min(scroll, maxScroll());
        scrollTarget = scroll;
    }

    private Button icon(int x, int y, int width, String sprite, Component name, Runnable action) {
        return addRenderableWidget(SpriteIconButton.builder(name, button -> action.run(), true)
                .bounds(x, y, width, 20)
                .sprite(Identifier.fromNamespaceAndPath(MOD_ID, "gallery/" + sprite), 16, 16)
                .withTootip().build());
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
            menu.add(button(6, y, RANGE_WIDTH, choice == range ? text.copy().withColor(0xffff55) : text, () -> {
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
            minecraft.execute(() -> {
                if (request == filterId && minecraft.gui.screen() == this) {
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
        return Math.max(0, Math.ceilDiv(matches.size(), columns) * rowHeight - (height - TOP * 2));
    }

    private void resizeGrid(int delta) {
        int first = scroll / rowHeight * columns;
        int next = Math.clamp(columns + delta, 2, 8);
        if (next == columns) {
            return;
        }
        GalleryConfig.COLUMNS.set(next);
        columnsChanged = true;
        rebuildWidgets();
        scroll = Math.min(maxScroll(), first / columns * rowHeight);
        scrollTarget = scroll;
    }

    @Override
    public boolean mouseScrolled(double x, double y, double dx, double dy) {
        closeMenu();
        if (minecraft.hasControlDown()) {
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
            scrollTarget = Math.clamp(scrollTarget - (int) (dy * Math.max(18, rowHeight / 3)), 0, maxScroll());
        }
        return true;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        if (drag != null && !minecraft.isWindowActive()) {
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
                scroll = Math.clamp(scroll + delta, 0, maxScroll());
                scrollTarget = scroll;
            }
            updateDragSelection();
        }
        int bottom = height - TOP;
        graphics.fill(5, TOP - 2, width - 5, bottom + 2, 0xba050507);
        graphics.centeredText(font, String.valueOf(columns), 36, height - 19, -1);
        if (selecting) {
            graphics.text(font, label("selected", selected.size()), 128, height - 19, -1);
        } else {
            graphics.centeredText(font, label("count", matches.size()), width / 2, height - 19, -1);
        }
        if (matches.isEmpty()) {
            graphics.centeredText(font, label(loading ? "loading" : "empty"), width / 2, height / 2, -1);
        }
        int rows = Math.ceilDiv(bottom - TOP + scroll % rowHeight, rowHeight);
        thumbnails.beginFrame();
        graphics.enableScissor(5, TOP, width - 5, bottom);
        int start = scroll / rowHeight * columns;
        for (int i = start; i < Math.min(matches.size(), start + rows * columns); i++) {
            int x = 8 + i % columns * cellWidth;
            int y = TOP + i / columns * rowHeight - scroll;
            drawPhoto(graphics, matches.get(i), x, y);
        }
        graphics.disableScissor();
        if (maxScroll() > 0) {
            int track = bottom - TOP;
            int size = Math.max(8, track * track / (maxScroll() + track));
            int y = TOP + (int) ((long) scroll * (track - size) / maxScroll());
            graphics.fill(width - 7, y, width - 5, y + size, 0xffbbbbbb);
        }
        super.extractRenderState(graphics);
        int x = 6 + RANGE_WIDTH - 11;
        for (int row = 0; row < 3; row++) {
            graphics.fill(x + row, 14 + row, x + 5 - row, 15 + row, -1);
        }
    }

    private void drawPhoto(GuiGraphicsExtractor graphics, Photo photo, int x, int y) {
        int center = x + cellWidth / 2;
        int h = rowHeight - 26;
        boolean hover = graphics.mouseX() >= x && graphics.mouseX() < x + cellWidth
                && graphics.mouseY() >= Math.max(TOP, y) && graphics.mouseY() < Math.min(height - TOP, y + rowHeight);
        graphics.fill(x + 2, y + 2, x + cellWidth - 2, y + h + 4, 0xff151515);
        PhotoTexture texture = thumbnails.get(photo);
        if (texture != null) {
            texture.draw(graphics, center, y + 3 + h / 2, cellWidth - 6, h);
        } else {
            graphics.centeredText(font, thumbnails.failed(photo) ? "!" : "…", center, y + h / 2, 0xffaaaaaa);
        }
        if (hover || selected.contains(photo)) {
            graphics.outline(x + 1, y + 1, cellWidth - 2, h + 4, selected.contains(photo) ? 0xffffce50 : -1);
        }
        if (hover || Favorites.contains(photo.name())) {
            graphics.fill(x + cellWidth - 16, y + 3, x + cellWidth - 3, y + 16, 0x99000000);
            graphics.centeredText(font, Favorites.contains(photo.name()) ? "★" : "☆", x + cellWidth - 10, y + 6, 0xffffd559);
        }
        graphics.centeredText(font, font.plainSubstrByWidth(photo.name(), cellWidth - 5), center, y + h + 6, -1);
        String date = dates.computeIfAbsent(photo, key -> DATE.format(key.taken()));
        if (font.width(date) < cellWidth - 4) {
            graphics.centeredText(font, date, center, y + h + 16, 0xffaaaaaa);
        }
        if (hover && menu.isEmpty() && drag == null) {
            graphics.setTooltipForNextFrame(Component.literal(photo.name() + " · " + date), graphics.mouseX(), graphics.mouseY());
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean twice) {
        drag = null;
        if (!menu.isEmpty()) {
            if (menu.stream().anyMatch(button -> button.isMouseOver(event.x(), event.y()))) {
                return super.mouseClicked(event, twice);
            }
            closeMenu();
            return true;
        }
        scrollTarget = scroll;
        int x = (int) event.x() - 8;
        int y = (int) event.y() - TOP + scroll;
        if (x < 0 || x >= cellWidth * columns || event.y() < TOP || event.y() >= height - TOP) {
            return super.mouseClicked(event, twice);
        }
        int index = y / rowHeight * columns + x / cellWidth;
        if (index >= matches.size()) {
            return false;
        }
        Photo photo = matches.get(index);
        if (selecting) {
            if (!event.isLeftMouse()) {
                return false;
            }
            clearFocus();
            drag = new DragSelection(matches, selected, index);
            dragX = event.x();
            dragY = event.y();
            lastDragFrame = 0;
            updateSelection();
        } else if (event.isRightMouse()) {
            openMenu(photo, (int) event.x(), (int) event.y());
        } else if (x % cellWidth >= cellWidth - 17 && y % rowHeight < 18) {
            Favorites.toggle(photo.name());
            filter();
        } else {
            minecraft.gui.setScreen(new PreviewScreen(this, matches, index));
        }
        return true;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (drag == null || !event.isLeftMouse()) {
            return super.mouseDragged(event, dx, dy);
        }
        moveDrag(event.x(), event.y());
        return true;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (drag == null || !event.isLeftMouse()) {
            return super.mouseReleased(event);
        }
        moveDrag(event.x(), event.y());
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
        int column = Math.clamp(Math.floorDiv((int) dragX - 8, cellWidth), 0, columns - 1);
        int y = Math.clamp((int) dragY, TOP, height - TOP - 1);
        int row = (y - TOP + scroll) / rowHeight;
        int index = Math.clamp(row * columns + column, 0, matches.size() - 1);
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
        menu.add(button(x, y + 21, 100, label("edit"), () -> minecraft.gui.setScreen(new EditorScreen(this, photo))));
        menu.add(button(x, y + 42, 100, label("rename"), () -> {
            var preview = new PreviewScreen(this, List.of(photo), 0);
            minecraft.gui.setScreen(preview);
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
    public boolean keyPressed(KeyEvent event) {
        if (!menu.isEmpty() && event.isEscape()) {
            closeMenu();
            return true;
        }
        return super.keyPressed(event);
    }

    private void deleteSelected() {
        confirmDelete(matches.stream().filter(selected::contains).toList());
    }

    private void confirmDelete(List<Photo> batch) {
        minecraft.gui.setScreen(new DeleteScreenshotsScreen(batch, yes -> {
            minecraft.gui.setScreen(this);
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
