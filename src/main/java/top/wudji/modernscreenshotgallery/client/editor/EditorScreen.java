package top.wudji.modernscreenshotgallery.client.editor;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractScrollArea;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.ScrollableLayout;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.layouts.LinearLayout;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import top.wudji.modernscreenshotgallery.client.PhotoScreen;
import top.wudji.modernscreenshotgallery.client.PhotoTexture;
import top.wudji.modernscreenshotgallery.client.config.CaptionSource;
import top.wudji.modernscreenshotgallery.client.config.GalleryConfig;
import top.wudji.modernscreenshotgallery.edit.CanvasEdit.Point;
import top.wudji.modernscreenshotgallery.edit.CanvasEdit.Tool;
import top.wudji.modernscreenshotgallery.edit.CanvasEdit;
import top.wudji.modernscreenshotgallery.edit.ColorGrade;
import top.wudji.modernscreenshotgallery.edit.EditSession;
import top.wudji.modernscreenshotgallery.edit.Palette;
import top.wudji.modernscreenshotgallery.edit.Watermark.Slot;
import top.wudji.modernscreenshotgallery.edit.Watermark;
import top.wudji.modernscreenshotgallery.library.Images;
import top.wudji.modernscreenshotgallery.library.Photo;

import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.Callable;
import java.util.function.Consumer;

public final class EditorScreen extends PhotoScreen {
    private static final String[] TABS = {"adjust", "watermark", "annotate"};
    private static final String[] SLIDERS = {"exposure", "contrast", "highlights", "shadows", "saturation",
            "vibrance", "temperature", "tint", "vignette", "sharpen"};
    private static final int[] COLORS = {0xff4848, 0xff9b38, 0xffdf37, 0x58d876, 0x47cfff, 0xb377fa, 0xffffff, 0x121212};
    private Photo photo;
    private final EditSession session = new EditSession();
    private final WatermarkFonts fonts = new WatermarkFonts();
    private final Badges badges = new Badges(minecraft);
    private final List<Point> points = new ArrayList<>();
    private record Source(BufferedImage image, PhotoTexture.Pixels pixels) {
    }

    private BufferedImage proxy;
    private PhotoTexture original;
    private PhotoTexture preview;
    private PhotoTexture.Bounds bounds;
    private int generation;
    private boolean dirty;
    private boolean rendering;
    private boolean comparing;
    private int tab;
    private ScrollableLayout options;
    private int panel;
    private int span;
    private int brush = 4;
    private int color = COLORS[0];
    private Tool tool = Tool.PEN;
    private String text = "";
    private boolean cropping;
    private int activeSlider = -1;
    private List<Watermark.Area> areas = List.of();
    private int imageWidth;
    private int imageHeight;
    private Slot editing;
    private int popupX;
    private int popupY;
    private String custom;
    private CaptionSource source;
    private EditBox input;
    private boolean metadataReady;

    public EditorScreen(Screen parent, Photo photo) {
        super(parent, "edit");
        this.photo = photo;
        badges.skin().thenRunAsync(() -> dirty = true, minecraft);
    }

    @Override
    public void added() {
        int request = ++generation;
        var path = photo.path();
        background(() -> Photo.load(path), result -> {
            if (generation == request) {
                photo = result;
                metadataReady = true;
                rebuildWidgets();
                dirty = true;
            }
        });
        background(() -> {
            var image = Images.read(path, 1280);
            return new Source(image, PhotoTexture.Pixels.prepare(image));
        }, source -> {
            if (generation == request) {
                proxy = source.image();
                original = new PhotoTexture(source.pixels());
                dirty = true;
            }
        });
    }

    @Override
    protected void init() {
        span = Math.clamp(width / 3, 132, 196);
        panel = width - span - 6;
        if (editing != null) {
            textPopup();
            return;
        }
        int step = Math.min(110, (width - 10) / 3);
        for (int i = 0; i < TABS.length; i++) {
            int index = i;
            button((width - 3 * step) / 2 + i * step, 4, step - 2, label(TABS[i]), () -> {
                tab = index;
                options = null;
                cropping = false;
                refresh();
            }).active = i != tab;
        }
        if (tab == 2) {
            annotations();
        } else {
            scrollingOptions();
        }
        int left = (width - 194) / 2;
        int y = height - 24;
        addRenderableWidget(new EditorToolButton(left, y, "undo", label("undo"), () -> history(false)));
        addRenderableWidget(new EditorToolButton(left + 26, y, "redo", label("redo"), () -> history(true)));
        addRenderableWidget(new EditorToolButton(left + 52, y, "reset", label("reset"), () -> {
            session.reset();
            refresh();
        }));
        addRenderableWidget(new EditorToolButton(left + 78, y, "compare", label("compare"), () -> comparing = true));

        addRenderableWidget(new EditorToolButton(left + 111, y, "copy", label("copy"), () -> copy(export())));
        addRenderableWidget(new EditorToolButton(left + 137, y, "save_as", label("saveAs"), this::save));
        addRenderableWidget(new EditorToolButton(left + 170, y, "back", CommonComponents.GUI_BACK, this::onClose));
    }

    private void scrollingOptions() {
        double offset = options == null ? 0 : options.getScrollAmount();
        var rows = LinearLayout.vertical().spacing(3);
        var scrollbar = AbstractScrollArea.defaultSettings(23);
        int spacing = 3;
        span -= scrollbar.scrollbarWidth() + spacing;
        if (tab == 0) {
            adjustments(rows);
        } else {
            watermark(rows);
        }
        options = new ScrollableLayout(minecraft, rows, height - 62, scrollbar, spacing,
                ScrollableLayout.ReserveStrategy.RIGHT, null);
        options.arrangeElements();
        options.setPosition(panel, 31);
        options.setScrollAmount(offset);
        options.visitWidgets(this::addRenderableWidget);
    }

    private Button option(LinearLayout row, int width, Component text, Runnable action) {
        return row.addChild(Button.builder(text, button -> action.run()).width(width).build());
    }

    private void adjustments(LinearLayout rows) {
        var preset = session.state().preset();
        option(rows, span, label(key(preset)), () ->
                change(state -> state.preset(next(preset, ColorGrade.Preset.values()))));
        for (int i = 0; i < SLIDERS.length; i++) {
            int index = i;
            rows.addChild(new AdjustmentSlider(0, 0, span, SLIDERS[index],
                    index < 8 ? -100 : 0, 100, 0, session.state().adjustment(index), value -> {
                session.change(state -> state.adjust(index, value), activeSlider == index);
                activeSlider = index;
                dirty = true;
            }));
        }
        int half = (span - 2) / 2;
        var first = rows.addChild(LinearLayout.horizontal().spacing(2));
        option(first, half, label("rotate"), () -> transform(Tool.ROTATE));
        option(first, span - half - 2, label("crop"), () -> {
            cropping = true;
            notice(label("dragCrop"));
        });
        var flips = rows.addChild(LinearLayout.horizontal().spacing(2));
        option(flips, half, label("flip_x"), () -> transform(Tool.FLIP_X));
        option(flips, span - half - 2, label("flip_y"), () -> transform(Tool.FLIP_Y));
        var ratios = rows.addChild(LinearLayout.horizontal().spacing(2));
        int third = (span - 4) / 3;
        option(ratios, third, Component.literal("16:9"), () -> crop(16.0 / 9));
        option(ratios, third, Component.literal("4:3"), () -> crop(4.0 / 3));
        option(ratios, span - third * 2 - 4, Component.literal("1:1"), () -> crop(1));
    }

    private void transform(Tool operation) {
        change(state -> state.add(new CanvasEdit(operation, List.of(), 0, 0, "")));
    }

    private void crop(double ratio) {
        if (bounds == null) {
            return;
        }
        double current = (double) bounds.width() / bounds.height();
        double x = Math.max(0, (1 - ratio / current) / 2);
        double y = Math.max(0, (1 - current / ratio) / 2);
        var selection = List.of(new Point(x, y), new Point(1 - x, 1 - y));
        change(state -> state.add(new CanvasEdit(Tool.CROP, selection, 0, 0, "")));
    }

    private void watermark(LinearLayout rows) {
        Watermark mark = session.state().mark();
        option(rows, span, label(mark == null ? "enableMark" : "disableMark"), () -> {
            Watermark defaults = new Watermark(GalleryConfig.TEMPLATE.get(), GalleryConfig.PALETTE.get(),
                    GalleryConfig.BADGE.get(), CaptionSource.defaultText(Slot.HEADING, photo),
                    CaptionSource.defaultText(Slot.SIGNATURE, photo), CaptionSource.defaultText(Slot.CAPTION, photo),
                    3, false, false, false, false);
            options = null;
            change(state -> state.mark(mark == null ? defaults : null));
        }).active = metadataReady;
        if (mark == null) {
            return;
        }
        option(rows, span, label(key(mark.template())), () -> updateMark(0));
        boolean dateOnly = mark.template() == Watermark.Template.CCD;
        option(rows, span, label(key(mark.mode())), () -> updateMark(1))
                .active = !dateOnly && mark.template() != Watermark.Template.FILM;
        option(rows, span, label(key(mark.badge())), () -> updateMark(2)).active = !dateOnly;
        var names = rows.addChild(LinearLayout.horizontal().spacing(2));
        int half = (span - 2) / 2;
        textButton(names, Slot.HEADING, half, mark).active = !dateOnly;
        textButton(names, Slot.SIGNATURE, span - half - 2, mark).active = !dateOnly;
        textButton(rows, Slot.CAPTION, span, mark);
        if (mark.template() == Watermark.Template.CORNER) {
            option(rows, span, label("corner" + mark.corner()), () -> updateMark(3));
        }
        var info = photo.info();
        if (info.describe().isBlank()) {
            option(rows, span, label("timeOnly"), this::rebuildWidgets).active = false;
        }
        markOption(rows, "graphics", 4, mark.graphics(), info.graphics());
        markOption(rows, "biome", 5, mark.biome(), info.biome());
        markOption(rows, "world", 6, mark.world(), info.world());
        markOption(rows, "coords", 7, mark.coordinates(), info.coordinates());
    }

    private Button textButton(LinearLayout row, Slot slot, int width, Watermark mark) {
        var button = Button.builder(label(key(slot)), clicked -> openText(slot, clicked.getX(), clicked.getY()))
                .width(width).build();
        button.setTooltip(Tooltip.create(mark.value(slot).isBlank()
                ? label("hidden") : Component.literal(mark.value(slot))));
        return row.addChild(button);
    }

    private void markOption(LinearLayout rows, String key, int index, boolean enabled, String value) {
        if (value != null) {
            Component text = Component.literal(enabled ? "✓ " : "○ ").append(label(key));
            option(rows, span, text, () -> updateMark(index));
        }
    }

    private void openText(Slot slot, int x, int y) {
        editing = slot;
        popupX = x;
        popupY = y;
        custom = session.state().mark().value(slot);
        source = CaptionSource.CUSTOM;
        for (CaptionSource choice : CaptionSource.values()) {
            if (choice != CaptionSource.CUSTOM && choice.resolve(photo, "").equals(custom) && !custom.isBlank()) {
                source = choice;
                break;
            }
        }
        if (custom.equals(CaptionSource.defaultText(slot, photo))) {
            source = CaptionSource.configured(slot);
        } else if (custom.isBlank()) {
            source = CaptionSource.HIDDEN;
        }
        rebuildWidgets();
    }

    private void textPopup() {
        popupX = Math.clamp(popupX, 6, width - 210);
        popupY = Math.clamp(popupY, 6, height - 158);
        int x = popupX + 4;
        int y = popupY + 19;
        presetButton(CaptionSource.PLAYER, x, y);
        presetButton(CaptionSource.TIME, x + 99, y);
        presetButton(CaptionSource.CAPTURED_WORLD, x, y + 22);
        presetButton(CaptionSource.CURRENT_WORLD, x + 99, y + 22);
        presetButton(CaptionSource.HIDDEN, x, y + 44);
        button(x + 99, y + 44, 97, label("restore"), () -> {
            source = CaptionSource.configured(editing);
            custom = CaptionSource.defaultText(editing, photo);
            rebuildWidgets();
        });
        input = field(x + 1, y + 68, 194, "custom", custom, value -> {
            custom = value;
            source = CaptionSource.CUSTOM;
        });
        presetButton(CaptionSource.AUTO_WORLD, x, y + 89);
        button(x + 99, y + 89, 97, label("makeDefault"), () -> applyText(true));
        button(x, y + 111, 97, label("cancel"), this::closePopup);
        button(x + 99, y + 111, 97, CommonComponents.GUI_DONE, () -> applyText(false));
    }

    private void presetButton(CaptionSource choice, int x, int y) {
        String value = choice.resolve(photo, "");
        var button = button(x, y, 97, label(key(choice)), () -> {
            source = choice;
            custom = value;
            rebuildWidgets();
        });
        button.active = choice == CaptionSource.HIDDEN || choice == CaptionSource.AUTO_WORLD || !value.isBlank();
        if (button.active && !value.isEmpty()) {
            button.setTooltip(Tooltip.create(Component.literal(value)));
        }
    }

    private void applyText(boolean saveDefault) {
        if (saveDefault) {
            if (source == CaptionSource.CUSTOM && custom.isBlank()) {
                source = CaptionSource.HIDDEN;
            }
            source.save(editing, custom);
        }
        var updated = session.state().mark().withText(editing, custom);
        editing = null;
        input = null;
        change(state -> state.mark(updated));
    }

    private void closePopup() {
        editing = null;
        input = null;
        rebuildWidgets();
    }

    private void updateMark(int index) {
        var mark = session.state().mark();
        change(state -> state.mark(new Watermark(
                index == 0 ? next(mark.template(), Watermark.Template.values()) : mark.template(),
                index == 1 ? next(mark.mode(), Palette.Mode.values()) : mark.mode(),
                index == 2 ? next(mark.badge(), Watermark.Badge.values()) : mark.badge(),
                mark.title(), mark.signature(), mark.caption(), index == 3 ? (mark.corner() + 1) % 4 : mark.corner(),
                mark.graphics() ^ index == 4, mark.biome() ^ index == 5,
                mark.world() ^ index == 6, mark.coordinates() ^ index == 7)));
    }

    private void annotations() {
        for (int i = 0; i < 6; i++) {
            Tool choice = Tool.values()[i];
            button(panel + (i % 3) * (span / 3), 31 + (i / 3) * 22, span / 3 - 1, label(key(choice)), () -> {
                tool = choice;
                rebuildWidgets();
            }).active = tool != choice;
        }
        for (int i = 0; i < COLORS.length; i++) {
            int rgb = COLORS[i];
            button(panel + i * span / 8, 76, span / 8, Component.literal(rgb == color ? "◆" : "■").withColor(rgb),
                    () -> {
                        color = rgb;
                        rebuildWidgets();
                    });
        }
        addRenderableWidget(new AdjustmentSlider(panel, 99, span, "size", 1, 20, 4, brush, n -> brush = n));
        if (tool == Tool.TEXT) {
            field(panel, 122, span, "text", text, value -> text = value);
        }
        button(panel, height - 52, span, label("clear"), () -> change(EditSession.State::clearAnnotations));
    }

    private static <T extends Enum<T>> T next(T value, T[] values) {
        return values[(value.ordinal() + 1) % values.length];
    }

    private static String key(Enum<?> value) {
        return value.name().toLowerCase(Locale.ROOT);
    }

    private void change(Consumer<EditSession.State> operation) {
        session.change(operation, false);
        refresh();
    }

    private void history(boolean forward) {
        session.step(forward);
        refresh();
    }

    private void refresh() {
        activeSlider = -1;
        points.clear();
        dirty = true;
        rebuildWidgets();
    }

    private Callable<BufferedImage> export() {
        var state = session.state();
        Photo current = photo;
        return () -> {
            var image = state.render(Images.read(current.path(), Integer.MAX_VALUE));
            var mark = state.mark();
            return mark == null ? image : mark.apply(image, current, badges.get(mark.badge()), fonts.get()).image();
        };
    }

    private void save() {
        var operation = export();
        notice(label("loading"));
        Photo current = photo;
        background(() -> Images.saveCopy(current, operation.call()),
                path -> notice(label("saved", path.getFileName().toString())));
    }

    private record Preview(PhotoTexture.Pixels pixels, List<Watermark.Area> areas) {
    }

    private void renderPreview() {
        if (!dirty || rendering || proxy == null) {
            return;
        }
        rendering = true;
        dirty = false;
        int request = generation;
        var source = proxy;
        var state = session.state();
        boolean showMark = tab == 1;
        Photo current = photo;
        CanvasEdit stroke = points.isEmpty() || cropping ? null : stroke();
        background(() -> {
            BufferedImage image = state.render(source);
            var mark = state.mark();
            if (showMark && mark != null) {
                var result = mark.apply(image, current, badges.get(mark.badge()), fonts.get());
                return new Preview(PhotoTexture.Pixels.prepare(result.image()), result.areas());
            }
            return new Preview(PhotoTexture.Pixels.prepare(stroke == null ? image : stroke.apply(image)), List.of());
        }, image -> {
            if (request == generation) {
                rendering = false;
                if (preview != null) {
                    preview.close();
                }
                preview = new PhotoTexture(image.pixels());
                areas = image.areas();
                imageWidth = image.pixels().width();
                imageHeight = image.pixels().height();
            }
        });
    }

    @Override
    protected void failure(Exception error) {
        rendering = false;
        super.failure(error);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        renderPreview();
        graphics.fill(5, 28, panel - 6, height - 28, 0xc0000000);
        graphics.fill(panel - 3, 28, width - 3, height - 28, 0x77000000);
        PhotoTexture image = comparing || preview == null ? original : preview;
        if (image != null) {
            bounds = image.draw(graphics, panel / 2, height / 2, panel - 18, height - 62);
            if (cropping && !points.isEmpty()) {
                Point a = points.getFirst();
                Point b = points.getLast();
                graphics.outline(bounds.x() + (int) (Math.min(a.x(), b.x()) * bounds.width()),
                        bounds.y() + (int) (Math.min(a.y(), b.y()) * bounds.height()),
                        (int) (Math.abs(a.x() - b.x()) * bounds.width()),
                        (int) (Math.abs(a.y() - b.y()) * bounds.height()), -1);
            }
        } else {
            graphics.centeredText(font, label("loading"), panel / 2, height / 2, -1);
        }
        if (editing != null) {
            graphics.fill(0, 0, width, height, 0x66000000);
            graphics.fill(popupX, popupY, popupX + 204, popupY + 154, 0xff17171b);
            graphics.outline(popupX, popupY, 204, 154, 0xffa5a5a5);
            graphics.centeredText(font, Component.empty().append(label(key(editing))).append(" · ")
                    .append(label(key(source))), popupX + 102, popupY + 6, -1);
        } else {
            Watermark.Area area = areaAt(graphics.mouseX(), graphics.mouseY());
            if (area != null) {
                PhotoTexture.Bounds region = screenArea(area);
                graphics.outline(region.x(), region.y(), region.width(), region.height(), 0xffffcc55);
                String value = session.state().mark().value(area.slot());
                Component hint = Component.literal(value).append("  ").append(label("editText"));
                graphics.setTooltipForNextFrame(hint, graphics.mouseX(), graphics.mouseY());
            }
        }
        super.extractRenderState(graphics);
    }

    private PhotoTexture.Bounds screenArea(Watermark.Area area) {
        int x = bounds.x() + area.x() * bounds.width() / imageWidth;
        int y = bounds.y() + area.y() * bounds.height() / imageHeight;
        return new PhotoTexture.Bounds(x - 2, y - 1, area.width() * bounds.width() / imageWidth + 4,
                area.height() * bounds.height() / imageHeight + 2);
    }

    private Watermark.Area areaAt(double x, double y) {
        if (tab == 1 && !comparing && bounds != null && session.state().mark() != null) {
            for (var area : areas) {
                if (screenArea(area).contains(x, y)) {
                    return area;
                }
            }
        }
        return null;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (editing != null) {
            if (event.isEscape()) {
                closePopup();
                return true;
            }
            if (event.isConfirmation() && input.isFocused()) {
                applyText(false);
                return true;
            }
            return super.keyPressed(event);
        }
        if (event.hasControlDownWithQuirk() && (event.input() == InputConstants.KEY_Z
                || event.input() == InputConstants.KEY_Y)) {
            history(event.input() == InputConstants.KEY_Y);
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean twice) {
        if (editing != null) {
            if (event.x() < popupX || event.x() > popupX + 204 || event.y() < popupY || event.y() > popupY + 154) {
                closePopup();
                return true;
            }
            return super.mouseClicked(event, twice);
        }
        var area = areaAt(event.x(), event.y());
        if (area != null) {
            openText(area.slot(), (int) event.x(), (int) event.y() + 3);
            return true;
        }
        if ((tab == 2 || cropping) && bounds != null && event.isLeftMouse() && bounds.contains(event.x(), event.y())) {
            clearFocus();
            if (tool == Tool.TEXT && !cropping && text.isBlank()) {
                notice(label("enterText"));
                return true;
            }
            points.add(point(event));
            return true;
        }
        return super.mouseClicked(event, twice);
    }

    @Override
    public boolean keyReleased(KeyEvent event) {
        if (comparing && event.isSelection()) {
            comparing = false;
            return true;
        }
        return super.keyReleased(event);
    }

    private Point point(MouseButtonEvent event) {
        return new Point(Math.clamp((event.x() - bounds.x()) / bounds.width(), 0, 1),
                Math.clamp((event.y() - bounds.y()) / bounds.height(), 0, 1));
    }

    private CanvasEdit stroke() {
        return new CanvasEdit(cropping ? Tool.CROP : tool, points, color, brush, text);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (points.isEmpty()) {
            return super.mouseDragged(event, dx, dy);
        }
        if ((cropping || tool != Tool.PEN) && points.size() > 1) {
            points.removeLast();
        }
        points.add(point(event));
        dirty = !cropping;
        return true;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        activeSlider = -1;
        comparing = false;
        if (points.isEmpty()) {
            return super.mouseReleased(event);
        }
        points.add(point(event));
        CanvasEdit edit = stroke();
        points.clear();
        if (cropping) {
            cropping = false;
            var first = edit.points().getFirst();
            var last = edit.points().getLast();
            if (Math.abs(first.x() - last.x()) < .01 || Math.abs(first.y() - last.y()) < .01) {
                return true;
            }
        }
        change(state -> state.add(edit));
        return true;
    }

    @Override
    public void removed() {
        generation++;
        if (original != null) {
            original.close();
            original = null;
        }
        if (preview != null) {
            preview.close();
            preview = null;
        }
        proxy = null;
        bounds = null;
        areas = List.of();
        rendering = false;
        comparing = false;
    }
}
