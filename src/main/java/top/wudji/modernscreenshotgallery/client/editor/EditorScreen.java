package top.wudji.modernscreenshotgallery.client.editor;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import top.wudji.modernscreenshotgallery.client.CompatGui;
import top.wudji.modernscreenshotgallery.client.McCompat;
import top.wudji.modernscreenshotgallery.client.PhotoScreen;
import top.wudji.modernscreenshotgallery.client.PhotoTexture;
import top.wudji.modernscreenshotgallery.client.config.CaptionSource;
import top.wudji.modernscreenshotgallery.client.config.GalleryConfig;
import top.wudji.modernscreenshotgallery.edit.CanvasEdit;
import top.wudji.modernscreenshotgallery.edit.CanvasEdit.Point;
import top.wudji.modernscreenshotgallery.edit.CanvasEdit.Tool;
import top.wudji.modernscreenshotgallery.edit.ColorGrade;
import top.wudji.modernscreenshotgallery.edit.EditSession;
import top.wudji.modernscreenshotgallery.edit.Palette;
import top.wudji.modernscreenshotgallery.edit.Watermark;
import top.wudji.modernscreenshotgallery.edit.Watermark.Slot;
import top.wudji.modernscreenshotgallery.library.Images;
import top.wudji.modernscreenshotgallery.library.Maths;
import top.wudji.modernscreenshotgallery.library.Photo;

import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.Callable;
import java.util.function.Consumer;

public final class EditorScreen extends PhotoScreen {
    private enum Tab {
        ANNOTATE, ADJUST, WATERMARK
    }

    private static final int OPTION_TOP = 31;
    private static final int OPTION_BOTTOM_MARGIN = 31;
    private static final int SCROLLBAR_WIDTH = 6;
    private static final int SCROLLBAR_GAP = 3;
    private static final String[] SLIDERS = {"exposure", "contrast", "highlights", "shadows", "saturation",
            "vibrance", "temperature", "tint", "vignette", "sharpen"};
    private static final int[] COLORS = {0xff4848, 0xff9b38, 0xffdf37, 0x58d876, 0x47cfff, 0xb377fa, 0xffffff, 0x121212};
    private Photo photo;
    private final EditSession session = new EditSession();
    private final WatermarkFonts fonts = new WatermarkFonts();
    private final Badges badges = new Badges(client);
    private final List<Point> points = new ArrayList<>();
    private final List<AbstractWidget> scrollWidgets = new ArrayList<>();
    private final List<Integer> scrollBaseY = new ArrayList<>();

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
    private Tab tab = Tab.ANNOTATE;
    private int optionScroll;
    private int optionContentHeight;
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
    private int popupHeight;
    private String custom;
    private CaptionSource source;
    private EditBox input;
    private boolean metadataReady;

    public EditorScreen(Screen parent, Photo photo) {
        super(parent, "edit");
        this.photo = photo;
        badges.skin().thenRunAsync(() -> dirty = true, client);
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
        }, result -> {
            if (generation == request) {
                proxy = result.image();
                original = new PhotoTexture(result.pixels());
                dirty = true;
            }
        });
    }

    @Override
    protected void init() {
        scrollWidgets.clear();
        scrollBaseY.clear();
        span = Maths.clamp(width / 3, 132, 196);
        panel = width - span - 6;
        if (editing != null) {
            textPopup();
            return;
        }
        Tab[] tabs = Tab.values();
        int step = Math.min(110, (width - 10) / tabs.length);
        int start = (width - tabs.length * step) / 2;
        for (Tab choice : tabs) {
            button(start + choice.ordinal() * step, 4, step - 2, label(key(choice)), () -> {
                tab = choice;
                optionScroll = 0;
                cropping = false;
                refresh();
            }).active = choice != tab;
        }
        if (tab == Tab.ANNOTATE) {
            annotations();
        } else {
            scrollingOptions();
        }
        int left = (width - 194) / 2;
        int y = height - 24;
        addRenderableWidget(EditorToolButton.create(left, y, "undo", label("undo"), () -> history(false)));
        addRenderableWidget(EditorToolButton.create(left + 26, y, "redo", label("redo"), () -> history(true)));
        addRenderableWidget(EditorToolButton.create(left + 52, y, "reset", label("reset"), () -> {
            session.reset();
            refresh();
        }));
        addRenderableWidget(EditorToolButton.create(left + 78, y, "compare", label("compare"), () -> comparing = true));

        addRenderableWidget(EditorToolButton.create(left + 111, y, "copy", label("copy"), () -> copy(export())));
        addRenderableWidget(EditorToolButton.create(left + 137, y, "save_as", label("saveAs"), this::save));
        addRenderableWidget(EditorToolButton.create(left + 170, y, "back", CommonComponents.GUI_BACK, this::onClose));
    }

    private int optionHeight() {
        return Math.max(24, height - OPTION_TOP - OPTION_BOTTOM_MARGIN);
    }

    private int maxOptionScroll() {
        return Math.max(0, optionContentHeight - Math.max(23, (optionHeight() / 23) * 23));
    }

    private <T extends AbstractWidget> T addScrollWidget(T widget) {
        scrollWidgets.add(widget);
        scrollBaseY.add(widget.getY());
        return addRenderableWidget(widget);
    }

    private void applyOptionScroll() {
        optionScroll = Maths.clamp(optionScroll, 0, maxOptionScroll());
        int bottom = OPTION_TOP + optionHeight();
        for (int i = 0; i < scrollWidgets.size(); i++) {
            AbstractWidget widget = scrollWidgets.get(i);
            int y = scrollBaseY.get(i) - optionScroll;
            widget.setY(y);
            McCompat.setVisible(widget, y >= OPTION_TOP && y + widget.getHeight() <= bottom);
        }
    }

    private void scrollingOptions() {
        span -= SCROLLBAR_WIDTH + SCROLLBAR_GAP;
        int y = OPTION_TOP;
        if (tab == Tab.ADJUST) {
            y = adjustments(y);
        } else {
            y = watermark(y);
        }
        optionContentHeight = Math.max(0, y - OPTION_TOP);
        applyOptionScroll();
    }

    private Button scrollOption(int x, int y, int w, Component text, Runnable action) {
        return addScrollWidget(Button.builder(text, button -> action.run()).bounds(x, y, w, 20).build());
    }

    private int adjustments(int y) {
        var preset = session.state().preset();
        scrollOption(panel, y, span, label(key(preset)), () ->
                change(state -> state.preset(next(preset, ColorGrade.Preset.values()))));
        y += 23;
        for (int i = 0; i < SLIDERS.length; i++) {
            int index = i;
            addScrollWidget(new AdjustmentSlider(panel, y, span, SLIDERS[index],
                    index < 8 ? -100 : 0, 100, 0, session.state().adjustment(index), value -> {
                session.change(state -> state.adjust(index, value), activeSlider == index);
                activeSlider = index;
                dirty = true;
            }));
            y += 23;
        }
        int half = (span - 2) / 2;
        scrollOption(panel, y, half, label("rotate"), () -> transform(Tool.ROTATE));
        scrollOption(panel + half + 2, y, span - half - 2, label("crop"), () -> {
            cropping = true;
            notice(label("dragCrop"));
        });
        y += 23;
        scrollOption(panel, y, half, label("flip_x"), () -> transform(Tool.FLIP_X));
        scrollOption(panel + half + 2, y, span - half - 2, label("flip_y"), () -> transform(Tool.FLIP_Y));
        y += 23;
        int third = (span - 4) / 3;
        scrollOption(panel, y, third, Component.literal("16:9"), () -> crop(16.0 / 9));
        scrollOption(panel + third + 2, y, third, Component.literal("4:3"), () -> crop(4.0 / 3));
        scrollOption(panel + (third + 2) * 2, y, span - third * 2 - 4, Component.literal("1:1"), () -> crop(1));
        return y + 23;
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

    private int watermark(int y) {
        Watermark mark = session.state().mark();
        scrollOption(panel, y, span, label(mark == null ? "enableMark" : "disableMark"), () -> {
            Watermark defaults = new Watermark(GalleryConfig.TEMPLATE.get(), GalleryConfig.PALETTE.get(),
                    GalleryConfig.BADGE.get(), CaptionSource.defaultText(Slot.HEADING, photo),
                    CaptionSource.defaultText(Slot.SIGNATURE, photo),
                    CaptionSource.defaultText(Slot.CAPTION, photo), 3);
            optionScroll = 0;
            change(state -> state.mark(mark == null ? defaults : null));
        }).active = metadataReady;
        y += 23;
        if (mark == null) {
            return y;
        }
        scrollOption(panel, y, span, label(key(mark.template())), () -> updateMark(0));
        y += 23;
        boolean dateOnly = mark.template() == Watermark.Template.CCD;
        scrollOption(panel, y, span, label(key(mark.mode())), () -> updateMark(1))
                .active = !dateOnly && mark.template() != Watermark.Template.FILM;
        y += 23;
        scrollOption(panel, y, span, label(key(mark.badge())), () -> updateMark(2)).active = !dateOnly;
        y += 23;
        int half = (span - 2) / 2;
        textButton(panel, y, Slot.HEADING, half, mark).active = !dateOnly;
        textButton(panel + half + 2, y, Slot.SIGNATURE, span - half - 2, mark).active = !dateOnly;
        y += 23;
        textButton(panel, y, Slot.CAPTION, span, mark);
        y += 23;
        if (mark.template() == Watermark.Template.CORNER) {
            scrollOption(panel, y, span, label("corner" + mark.corner()), () -> updateMark(3));
            y += 23;
        }
        return y;
    }

    private Button textButton(int x, int y, Slot slot, int w, Watermark mark) {
        var button = Button.builder(label(key(slot)), clicked -> openText(slot, clicked.getX(), clicked.getY() + 20))
                .bounds(x, y, w, 20).build();
        button.setTooltip(Tooltip.create(mark.value(slot).isBlank()
                ? label("hidden") : Component.literal(mark.value(slot))));
        return addScrollWidget(button);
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
        var captured = CaptionSource.captured(photo);
        popupHeight = 132 + 22 * Maths.ceilDiv(captured.size(), 2);
        popupX = Maths.clamp(popupX, 6, width - 210);
        popupY = Maths.clamp(popupY, 6, height - popupHeight - 4);
        int x = popupX + 4;
        int y = popupY + 19;
        presetButton(CaptionSource.PLAYER, x, y, 97);
        presetButton(CaptionSource.TIME, x + 99, y, 97);
        presetButton(CaptionSource.AUTO_WORLD, x, y + 22, 97);
        presetButton(CaptionSource.CURRENT_WORLD, x + 99, y + 22, 97);
        y += 44;
        for (int i = 0; i < captured.size(); i += 2) {
            boolean pair = i + 1 < captured.size();
            presetButton(captured.get(i), x, y, pair ? 97 : 196);
            if (pair) {
                presetButton(captured.get(i + 1), x + 99, y, 97);
            }
            y += 22;
        }
        presetButton(CaptionSource.HIDDEN, x, y, 97);
        button(x + 99, y, 97, label("restore"), () -> {
            source = CaptionSource.configured(editing);
            custom = CaptionSource.defaultText(editing, photo);
            rebuildWidgets();
        });
        input = field(x + 1, y + 24, 194, "custom", custom, value -> {
            custom = value;
            source = CaptionSource.CUSTOM;
        });
        button(x, y + 45, 76, label("makeDefault"), () -> applyText(true));
        button(x + 78, y + 45, 58, label("cancel"), this::closePopup);
        button(x + 138, y + 45, 58, CommonComponents.GUI_DONE, () -> applyText(false));
    }

    private void presetButton(CaptionSource choice, int x, int y, int w) {
        String value = choice.resolve(photo, "");
        Component name = label(key(choice));
        if (choice == CaptionSource.CAPTURED_COORDS) {
            name = McCompat.colored(name, 0xff6666);
        }
        var button = button(x, y, w, name, () -> {
            source = choice;
            custom = value;
            rebuildWidgets();
        });
        button.active = choice == CaptionSource.HIDDEN || choice == CaptionSource.AUTO_WORLD || !value.isBlank();
        if (choice == CaptionSource.CAPTURED_COORDS) {
            button.setTooltip(Tooltip.create(label("coords").copy().append("\n").append(value)));
        } else if (!value.isBlank()) {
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
                mark.title(), mark.signature(), mark.caption(), index == 3 ? (mark.corner() + 1) % 4 : mark.corner())));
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
            button(panel + i * span / 8, 76, span / 8,
                    McCompat.colored(Component.literal(rgb == color ? "◆" : "■"), rgb),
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
        var sourceImage = proxy;
        var state = session.state();
        boolean showMark = tab == Tab.WATERMARK;
        Photo current = photo;
        CanvasEdit stroke = points.isEmpty() || cropping ? null : stroke();
        background(() -> {
            BufferedImage image = state.render(sourceImage);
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
    protected void renderScreen(CompatGui gui) {
        renderPreview();
        gui.fill(5, 28, panel - 6, height - 28, 0xc0000000);
        gui.fill(panel - 3, 28, width - 3, height - 28, 0x77000000);
        PhotoTexture image = comparing || preview == null ? original : preview;
        if (image != null) {
            bounds = image.draw(gui, panel / 2, height / 2, panel - 18, height - 62);
            if (cropping && !points.isEmpty()) {
                Point a = points.get(0);
                Point b = points.get(points.size() - 1);
                gui.outline(bounds.x() + (int) (Math.min(a.x(), b.x()) * bounds.width()),
                        bounds.y() + (int) (Math.min(a.y(), b.y()) * bounds.height()),
                        (int) (Math.abs(a.x() - b.x()) * bounds.width()),
                        (int) (Math.abs(a.y() - b.y()) * bounds.height()), -1);
            }
        } else {
            gui.centeredText(font, label("loading"), panel / 2, height / 2, -1);
        }
        if (editing != null) {
            gui.fill(0, 0, width, height, 0x66000000);
            gui.fill(popupX, popupY, popupX + 204, popupY + popupHeight, 0xff17171b);
            gui.outline(popupX, popupY, 204, popupHeight, 0xffa5a5a5);
            gui.centeredText(font, Component.empty().append(label(key(editing))).append(" · ")
                    .append(label(key(source))), popupX + 102, popupY + 6, -1);
        } else {
            Watermark.Area area = areaAt(gui.mouseX(), gui.mouseY());
            if (area != null) {
                PhotoTexture.Bounds region = screenArea(area);
                gui.outline(region.x(), region.y(), region.width(), region.height(), 0xffffcc55);
                String value = session.state().mark().value(area.slot());
                Component hint = Component.literal(value).append("  ").append(label("editText"));
                gui.tooltip(font, hint, gui.mouseX(), gui.mouseY());
            }
        }
        if (editing == null && tab != Tab.ANNOTATE && maxOptionScroll() > 0) {
            int track = optionHeight();
            int barSize = Math.max(12, track * track / (maxOptionScroll() + track));
            int barY = OPTION_TOP + (int) ((long) optionScroll * (track - barSize) / maxOptionScroll());
            int barX = panel + span + SCROLLBAR_GAP;
            gui.fill(barX, OPTION_TOP, barX + SCROLLBAR_WIDTH, OPTION_TOP + track, 0x66000000);
            gui.fill(barX + 1, barY, barX + SCROLLBAR_WIDTH - 1, barY + barSize, 0xffc0c0c0);
        }
        renderWidgets(gui);
    }

    private PhotoTexture.Bounds screenArea(Watermark.Area area) {
        int x = bounds.x() + area.x() * bounds.width() / imageWidth;
        int y = bounds.y() + area.y() * bounds.height() / imageHeight;
        return new PhotoTexture.Bounds(x - 2, y - 1, area.width() * bounds.width() / imageWidth + 4,
                area.height() * bounds.height() / imageHeight + 2);
    }

    private Watermark.Area areaAt(double x, double y) {
        if (tab == Tab.WATERMARK && !comparing && bounds != null && session.state().mark() != null) {
            for (var area : areas) {
                if (screenArea(area).contains(x, y)) {
                    return area;
                }
            }
        }
        return null;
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
        if (editing == null && tab != Tab.ANNOTATE && x >= panel - 3 && y >= OPTION_TOP
                && y < OPTION_TOP + optionHeight() && maxOptionScroll() > 0) {
            optionScroll = Maths.clamp(optionScroll - (int) (dy * 23), 0, maxOptionScroll());
            applyOptionScroll();
            return true;
        }
        return false;
    }

    @Override
    protected boolean keyDown(int key, int modifiers) {
        if (editing != null) {
            if (key == InputConstants.KEY_ESCAPE) {
                closePopup();
                return true;
            }
            if ((key == InputConstants.KEY_RETURN || key == InputConstants.KEY_NUMPADENTER)
                    && input != null && input.isFocused()) {
                applyText(false);
                return true;
            }
            return false;
        }
        if (McCompat.hasControlDown(client) && (key == InputConstants.KEY_Z || key == InputConstants.KEY_Y)) {
            history(key == InputConstants.KEY_Y);
            return true;
        }
        return false;
    }

    @Override
    protected boolean pointerDown(double x, double y, int button, boolean twice) {
        if (editing != null) {
            if (x < popupX || x >= popupX + 204 || y < popupY || y >= popupY + popupHeight) {
                closePopup();
                return true;
            }
            return false;
        }
        var area = areaAt(x, y);
        if (area != null) {
            openText(area.slot(), (int) x, (int) y + 3);
            return true;
        }
        if ((tab == Tab.ANNOTATE || cropping) && bounds != null && button == 0 && bounds.contains(x, y)) {
            McCompat.clearFocus(this);
            if (tool == Tool.TEXT && !cropping && text.isBlank()) {
                notice(label("enterText"));
                return true;
            }
            points.add(point(x, y));
            return true;
        }
        return false;
    }

    @Override
    protected boolean keyUp(int key, int modifiers) {
        if (comparing && (key == InputConstants.KEY_RETURN || key == InputConstants.KEY_NUMPADENTER
                || key == InputConstants.KEY_SPACE)) {
            comparing = false;
            return true;
        }
        return false;
    }

    private Point point(double x, double y) {
        return new Point(Maths.clamp((x - bounds.x()) / bounds.width(), 0, 1),
                Maths.clamp((y - bounds.y()) / bounds.height(), 0, 1));
    }

    private CanvasEdit stroke() {
        return new CanvasEdit(cropping ? Tool.CROP : tool, points, color, brush, text);
    }

    @Override
    protected boolean pointerDrag(double x, double y, int button, double dx, double dy) {
        if (points.isEmpty()) {
            return false;
        }
        if ((cropping || tool != Tool.PEN) && points.size() > 1) {
            points.remove(points.size() - 1);
        }
        points.add(point(x, y));
        dirty = !cropping;
        return true;
    }

    @Override
    protected boolean pointerUp(double x, double y, int button) {
        activeSlider = -1;
        comparing = false;
        if (points.isEmpty()) {
            return false;
        }
        points.add(point(x, y));
        CanvasEdit edit = stroke();
        points.clear();
        if (cropping) {
            cropping = false;
            var first = edit.points().get(0);
            var last = edit.points().get(edit.points().size() - 1);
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
