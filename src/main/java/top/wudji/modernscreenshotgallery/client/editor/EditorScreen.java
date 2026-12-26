package top.wudji.modernscreenshotgallery.client.editor;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import top.wudji.modernscreenshotgallery.client.PhotoScreen;
import top.wudji.modernscreenshotgallery.client.PhotoTexture;
import top.wudji.modernscreenshotgallery.client.config.GalleryConfig;
import top.wudji.modernscreenshotgallery.edit.CanvasEdit.Point;
import top.wudji.modernscreenshotgallery.edit.CanvasEdit.Tool;
import top.wudji.modernscreenshotgallery.edit.CanvasEdit;
import top.wudji.modernscreenshotgallery.edit.ColorGrade;
import top.wudji.modernscreenshotgallery.edit.EditSession;
import top.wudji.modernscreenshotgallery.edit.Palette;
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
    private int page;
    private int panel;
    private int span;
    private int brush = 4;
    private int color = COLORS[0];
    private Tool tool = Tool.PEN;
    private String text = "";
    private boolean cropping;
    private int activeSlider = -1;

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
        int step = Math.min(110, (width - 10) / 3);
        for (int i = 0; i < TABS.length; i++) {
            int index = i;
            button((width - 3 * step) / 2 + i * step, 4, step - 2, label(TABS[i]), () -> {
                tab = index;
                page = 0;
                cropping = false;
                refresh();
            }).active = i != tab;
        }
        switch (tab) {
            case 0 -> adjustments();
            case 1 -> watermark();
            case 2 -> annotations();
        }
        int w = Math.min(76, (width - 6) / 7);
        int left = (width - w * 7) / 2;
        int y = height - 24;
        button(left, y, w - 1, label("undo"), () -> history(false));
        button(left + w, y, w - 1, label("redo"), () -> history(true));
        button(left + w * 2, y, w - 1, label("reset"), () -> {
            session.reset();
            refresh();
        });
        button(left + w * 3, y, w - 1, label("compare"), () -> comparing = true);
        button(left + w * 4, y, w - 1, label("copy"), () -> copy(export()));
        button(left + w * 5, y, w - 1, label("saveAs"), this::save);
        button(left + w * 6, y, w - 1, CommonComponents.GUI_BACK, this::onClose);
    }

    private void adjustments() {
        var preset = session.state().preset();
        button(panel, 31, span, label(key(preset)), () ->
                change(state -> state.preset(next(preset, ColorGrade.Preset.values()))));
        int rows = Math.clamp((height - 110) / 22, 2, 5);
        int pages = Math.ceilDiv(SLIDERS.length, rows) + 1;
        page = Math.min(page, pages - 1);
        if (page == pages - 1) {
            geometry();
        } else {
            for (int i = 0; i < rows && i + page * rows < SLIDERS.length; i++) {
                int index = page * rows + i;
                addRenderableWidget(new AdjustmentSlider(panel, 54 + i * 22, span, SLIDERS[index],
                        index < 8 ? -100 : 0, 100, 0, session.state().adjustment(index), value -> {
                    session.change(state -> state.adjust(index, value), activeSlider == index);
                    activeSlider = index;
                    dirty = true;
                }));
            }
        }
        pages(pages);
    }

    private void pages(int count) {
        button(panel, height - 52, span, Component.literal("‹   " + (page + 1) + " / " + count + "   ›"), () -> {
            page = (page + (minecraft.hasShiftDown() ? count - 1 : 1)) % count;
            rebuildWidgets();
        });
    }

    private void geometry() {
        int w = span / 2;
        button(panel, 54, w - 1, label("rotate"), () -> transform(Tool.ROTATE));
        button(panel + w, 54, w, label("crop"), () -> {
            cropping = true;
            notice(label("dragCrop"));
        });
        button(panel, 77, w - 1, label("flip_x"), () -> transform(Tool.FLIP_X));
        button(panel + w, 77, w, label("flip_y"), () -> transform(Tool.FLIP_Y));
        String[] names = {"16:9", "4:3", "1:1"};
        double[] ratios = {16.0 / 9, 4.0 / 3, 1};
        for (int i = 0; i < ratios.length; i++) {
            double ratio = ratios[i];
            button(panel + i * span / 3, 100, span / 3 - 1, Component.literal(names[i]), () -> crop(ratio));
        }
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

    private void watermark() {
        Watermark mark = session.state().mark();
        button(panel, 31, span, label(mark == null ? "enableMark" : "disableMark"), () -> {
            Watermark defaults = new Watermark(GalleryConfig.TEMPLATE.get(), GalleryConfig.PALETTE.get(),
                    GalleryConfig.BADGE.get(), "", GalleryConfig.SIGNATURE.get(), 3, false, false, false, false);
            change(state -> state.mark(mark == null ? defaults : null));
        });
        if (mark == null) {
            return;
        }
        if (page == 0) {
            button(panel, 54, span, label(key(mark.template())), () -> updateMark(0));
            button(panel, 77, span, label(key(mark.mode())), () -> updateMark(1));
            button(panel, 100, span, label(key(mark.badge())), () -> updateMark(2));
        } else if (page == 1) {
            field(panel, 55, span, "heading", mark.title(), value -> caption(true, value));
            field(panel, 78, span, "signature", mark.signature(), value -> caption(false, value));
            button(panel, 100, span, label("corner" + mark.corner()), () -> updateMark(3));
        } else {
            var info = photo.info();
            if (info.describe().isBlank()) {
                button(panel, 54, span, label("timeOnly"), this::rebuildWidgets).active = false;
            }
            markOption(54, "graphics", 4, mark.graphics(), info.graphics());
            markOption(77, "biome", 5, mark.biome(), info.biome());
            markOption(100, "world", 6, mark.world(), info.world());
            markOption(123, "coords", 7, mark.coordinates(), info.coordinates());
        }
        pages(3);
    }

    private void markOption(int y, String key, int index, boolean enabled, String value) {
        if (value != null) {
            Component text = Component.literal(enabled ? "✓ " : "○ ").append(label(key));
            button(panel, y, span, text, () -> updateMark(index));
        }
    }

    private void caption(boolean title, String value) {
        var mark = session.state().mark();
        session.change(state -> state.mark(new Watermark(mark.template(), mark.mode(), mark.badge(),
                title ? value : mark.title(), title ? mark.signature() : value, mark.corner(), mark.graphics(),
                mark.biome(), mark.world(), mark.coordinates())), false);
        dirty = true;
    }

    private void updateMark(int index) {
        var mark = session.state().mark();
        change(state -> state.mark(new Watermark(
                index == 0 ? next(mark.template(), Watermark.Template.values()) : mark.template(),
                index == 1 ? next(mark.mode(), Palette.Mode.values()) : mark.mode(),
                index == 2 ? next(mark.badge(), Watermark.Badge.values()) : mark.badge(),
                mark.title(), mark.signature(), index == 3 ? (mark.corner() + 1) % 4 : mark.corner(),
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
        return () -> state.render(Images.read(current.path(), Integer.MAX_VALUE), current, badges::get, true);
    }

    private void save() {
        var operation = export();
        notice(label("loading"));
        Photo current = photo;
        background(() -> Images.saveCopy(current, operation.call()),
                path -> notice(label("saved", path.getFileName().toString())));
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
            BufferedImage image = state.render(source, current, badges::get, showMark);
            return PhotoTexture.Pixels.prepare(stroke == null ? image : stroke.apply(image));
        }, image -> {
            if (request == generation) {
                rendering = false;
                if (preview != null) {
                    preview.close();
                }
                preview = new PhotoTexture(image);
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
        super.extractRenderState(graphics);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.hasControlDownWithQuirk() && (event.input() == InputConstants.KEY_Z
                || event.input() == InputConstants.KEY_Y)) {
            history(event.input() == InputConstants.KEY_Y);
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean twice) {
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
        rendering = false;
        comparing = false;
    }
}
