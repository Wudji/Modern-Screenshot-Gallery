package top.wudji.modernscreenshotgallery.client;

import com.mojang.blaze3d.Blaze3D;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import top.wudji.modernscreenshotgallery.client.config.ConfigScreen;
import top.wudji.modernscreenshotgallery.client.config.GalleryConfig;
import top.wudji.modernscreenshotgallery.client.editor.EditorScreen;
import top.wudji.modernscreenshotgallery.library.Images;
import top.wudji.modernscreenshotgallery.library.Photo;
import top.wudji.modernscreenshotgallery.library.PngMetadata;

import java.io.IOException;
import java.nio.file.Files;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static top.wudji.modernscreenshotgallery.ModernScreenshotGallery.LOGGER;

public final class GalleryScreen extends PhotoScreen {
    private static final int TOP = 30;
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy.MM.dd HH:mm");
    private static final String[] SORTS = {"latest", "oldest", "alphabetical", "favorites"};
    private static final ExecutorService SEARCH = Executors.newSingleThreadExecutor(
            Thread.ofPlatform().daemon().name("Gallery search").factory());
    private final Map<Photo, String> dates = new HashMap<>();
    private final Map<Photo, String> metadata = new ConcurrentHashMap<>();
    private Future<?> search;
    private int queryId;
    private final Set<Photo> selected = new HashSet<>();
    private List<Photo> photos = List.of();
    private List<Photo> matches = List.of();
    private Thumbnails thumbnails;
    private String query = "";
    private final List<Button> menu = new ArrayList<>();
    private Button deleteButton;
    private Button exportButton;
    private boolean loading;
    private boolean selecting;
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
                if (!metadata.isEmpty()) {
                    metadata.keySet().retainAll(new HashSet<>(photos));
                }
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
        menu.clear();
        int right = width - 6;
        field(7, 6, right - 207, "search", query, text -> {
            query = text;
            scroll = 0;
            scrollTarget = 0;
            filter();
        });
        button(right - 196, 5, 67, label(SORTS[sort]), () -> {
            sort = (sort + 1) % SORTS.length;
            scroll = 0;
            scrollTarget = 0;
            filter();
            rebuildWidgets();
        });
        button(right - 126, 5, 40, label("refresh"), this::refresh);
        button(right - 83, 5, 42, label("folder"), () -> Blaze3D.openPath(folder));
        button(right - 38, 5, 38, label("settings"), () -> minecraft.gui.setScreen(new ConfigScreen(this)));
        button(6, height - 25, 20, Component.literal("−"), () -> resizeGrid(-1))
                .setTooltip(Tooltip.create(label("zoomHint")));
        button(46, height - 25, 20, Component.literal("+"), () -> resizeGrid(1))
                .setTooltip(Tooltip.create(label("zoomHint")));
        button(72, height - 25, 56, label(selecting ? "cancel" : "select"), () -> {
            selecting = !selecting;
            selected.clear();
            rebuildWidgets();
        });
        if (selecting) {
            deleteButton = button(131, height - 25, 52, label("delete"), this::deleteSelected);
            exportButton = button(186, height - 25, 54, label("export"), this::exportSelected);
            updateSelection();
        }
        button(width - 76, height - 25, 70, CommonComponents.GUI_DONE, this::onClose);
        columns = GalleryConfig.COLUMNS.get();
        cellWidth = (width - 16) / columns;
        int maxRows = GalleryConfig.LIMIT.get() / columns - 1;
        rowHeight = Math.max((cellWidth - 6) * 9 / 16 + 26, Math.ceilDiv(height - 2 * TOP, maxRows));
        scroll = Math.min(scroll, maxScroll());
        scrollTarget = scroll;
    }

    private void filter() {
        String term = query.strip().toLowerCase(Locale.ROOT);
        Comparator<Photo> order = Comparator.comparingLong(Photo::modified).reversed();
        if (sort == 1) {
            order = order.reversed();
        } else if (sort == 2) {
            order = Comparator.comparing(Photo::name, String.CASE_INSENSITIVE_ORDER);
        }
        if (search != null) {
            search.cancel(true);
        }
        int request = ++queryId;
        List<Photo> source = photos;
        var comparator = order.thenComparing(Photo::name);
        boolean favoritesOnly = sort == 3;
        Set<String> favorites = favoritesOnly ? Favorites.snapshot() : Set.of();
        search = SEARCH.submit(() -> {
            var candidates = source.stream().filter(photo -> !favoritesOnly || favorites.contains(photo.name()))
                    .sorted(comparator).toList();
            if (term.isEmpty()) {
                publish(candidates, request);
            } else {
                search(candidates, term, request);
            }
        });
    }

    private void search(List<Photo> candidates, String term, int request) {
        List<Photo> names = candidates.stream()
                .filter(photo -> photo.name().toLowerCase(Locale.ROOT).contains(term)).toList();
        publish(names, request);
        Set<Photo> results = new HashSet<>(names);
        long update = System.nanoTime();
        for (Photo photo : candidates) {
            if (Thread.currentThread().isInterrupted()) {
                return;
            }
            if (!results.contains(photo) && metadata.computeIfAbsent(photo, this::details).contains(term)) {
                results.add(photo);
                if (System.nanoTime() - update > 200_000_000L) {
                    publish(candidates.stream().filter(results::contains).toList(), request);
                    update = System.nanoTime();
                }
            }
        }
        if (results.size() > names.size()) {
            publish(candidates.stream().filter(results::contains).toList(), request);
        }
    }

    private String details(Photo photo) {
        if (photo.name().toLowerCase(Locale.ROOT).endsWith(".png")) {
            try {
                var info = PngMetadata.read(photo.path());
                return info == null ? "" : info.describe().toLowerCase(Locale.ROOT);
            } catch (IOException error) {
                LOGGER.debug("Cannot search {}", photo.path(), error);
            }
        }
        return "";
    }

    private void publish(List<Photo> results, int request) {
        minecraft.execute(() -> {
            if (request == queryId && minecraft.gui.screen() == this) {
                showMatches(results);
            }
        });
    }

    private void showMatches(List<Photo> results) {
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
        deleteButton.active = !selected.isEmpty();
        exportButton.active = !selected.isEmpty();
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
            if (scroll == scrollTarget) {
                lastScrollFrame = System.nanoTime();
            }
            scrollTarget = Math.clamp(scrollTarget - (int) (dy * Math.max(18, rowHeight / 3)), 0, maxScroll());
        }
        return true;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        if (scroll != scrollTarget) {
            long now = System.nanoTime();
            double distance = (scrollTarget - scroll) * (1 - Math.exp((lastScrollFrame - now) / 55_000_000.0));
            scroll += (int) Math.copySign(Math.ceil(Math.abs(distance)), distance);
            lastScrollFrame = now;
        }
        int bottom = height - TOP;
        graphics.fill(5, TOP - 2, width - 5, bottom + 2, 0xba050507);
        graphics.centeredText(font, String.valueOf(columns), 36, height - 19, -1);
        if (!selecting) {
            graphics.centeredText(font, label("count", matches.size()), (width + 50) / 2, height - 19, -1);
        } else if (width > 355) {
            graphics.text(font, String.valueOf(selected.size()), 245, height - 19, -1);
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
        if (hover && menu.isEmpty()) {
            graphics.setTooltipForNextFrame(Component.literal(photo.name() + " · " + date), graphics.mouseX(), graphics.mouseY());
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean twice) {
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
            if (!selected.add(photo)) {
                selected.remove(photo);
            }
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
        confirmDelete(List.copyOf(selected));
    }

    private void confirmDelete(List<Photo> batch) {
        minecraft.gui.setScreen(new ConfirmScreen(yes -> {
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
        }, label("confirmDelete", batch.size()), Component.literal(batch.getFirst().name())));
    }

    private void exportSelected() {
        var batch = List.copyOf(selected);
        background(() -> {
            var output = Files.createTempDirectory(folder, "export-");
            for (Photo photo : batch) {
                Images.export(photo, output);
            }
            return output;
        }, Blaze3D::openPath);
    }

    @Override
    public void removed() {
        if (columnsChanged) {
            GalleryConfig.SPEC.save();
            columnsChanged = false;
        }
        if (search != null) {
            search.cancel(true);
        }
        thumbnails.close();
    }
}
