package top.wudji.modernscreenshotgallery.edit;

import top.wudji.modernscreenshotgallery.library.CaptureInfo;
import top.wudji.modernscreenshotgallery.library.Photo;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

public record Watermark(Template template, Palette.Mode mode, Badge badge, String title, String signature,
                        String caption, int corner, boolean graphics, boolean biome, boolean world, boolean coordinates) {
    public enum Template {
        FLAGSHIP_BAR, FRAME, GLASS, POLAROID, FILM, CCD, CORNER
    }

    public enum Badge {
        PLAYER_HEAD, GRASS, REDSTONE, EMERALD, APPLE, NONE
    }

    public enum Slot {
        HEADING, SIGNATURE, CAPTION
    }

    public record Area(Slot slot, int x, int y, int width, int height) {
    }

    public record Result(BufferedImage image, List<Area> areas) {
    }

    public static String time(Photo photo) {
        return photo.taken().format(DateTimeFormatter.ofPattern("yyyy.MM.dd  HH:mm"));
    }

    public String value(Slot slot) {
        return switch (slot) {
            case HEADING -> title;
            case SIGNATURE -> signature;
            case CAPTION -> caption;
        };
    }

    public Watermark withText(Slot slot, String value) {
        return new Watermark(template, mode, badge, slot == Slot.HEADING ? value : title,
                slot == Slot.SIGNATURE ? value : signature, slot == Slot.CAPTION ? value : caption,
                corner, graphics, biome, world, coordinates);
    }

    public Result apply(BufferedImage image, Photo photo, BufferedImage icon, PixelFont font) {
        int width = image.getWidth();
        int height = image.getHeight();
        int unit = Math.max(1, Math.min(width / 36, height / 18));
        int padding = switch (template) {
            case FRAME -> unit;
            case POLAROID -> unit * 3 / 4;
            case GLASS -> 2 * unit;
            default -> 0;
        };
        int top = template == Template.FILM ? unit : padding;
        int footer = switch (template) {
            case FLAGSHIP_BAR -> unit * 5 / 2;
            case POLAROID -> unit * 4;
            case FRAME -> unit * 7 / 2;
            case GLASS, FILM -> unit * 3;
            default -> 0;
        };
        int w = width + padding * 2;
        int h = height + top + footer;
        var output = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        var g = output.createGraphics();
        Palette palette;
        if (template == Template.GLASS) {
            palette = GlassFrame.draw(output, image, padding, mode);
        } else {
            palette = Palette.extract(image, template == Template.FILM ? Palette.Mode.BLACK : mode);
            g.setColor(palette.background());
            g.fillRect(0, 0, w, h);
            g.drawImage(image, padding, top, null);
        }
        if (template == Template.FILM) {
            g.setColor(new Color(0xccc5ae));
            int step = Math.max(2, unit * 3 / 2);
            for (int x = (width % step + step / 2) / 2; x + step / 2 <= width; x += step) {
                g.fillRect(x, unit / 3, step / 2, unit / 3);
                g.fillRect(x, h - unit * 2 / 3, step / 2, unit / 3);
            }
        }
        var info = photo.info();
        String details = new CaptureInfo(graphics ? info.graphics() : null, biome ? info.biome() : null,
                world ? info.world() : null, coordinates ? info.coordinates() : null).describe();
        var layout = new Layout(g, font, palette, unit);
        int y = top + height + footer / 2;
        switch (template) {
            case FRAME -> layout.centered(icon, w, y, details);
            case CCD, CORNER -> layout.stamp(icon, w, h, photo, details);
            case POLAROID -> layout.print(icon, w, y, details);
            case GLASS, FILM, FLAGSHIP_BAR -> {
                int margin = Math.max(unit, padding);
                if (template == Template.FILM) {
                    y -= unit / 2;
                }
                layout.bar(icon, margin, w - margin, y, details);
            }
        }
        g.dispose();
        return new Result(output, List.copyOf(layout.areas));
    }

    // The editor uses the same text bounds as the exported image.
    private final class Layout {
        private final List<Area> areas = new ArrayList<>();
        private final Graphics2D g;
        private final PixelFont font;
        private final Palette palette;
        private final int unit;
        private final int large;
        private final int small;

        Layout(Graphics2D g, PixelFont font, Palette palette, int unit) {
            this.g = g;
            this.font = font;
            this.palette = palette;
            this.unit = unit;
            small = unit < 24 ? Math.max(1, unit * 2 / 3) : Math.max(1, (unit + 2) / 25) * 16;
            large = unit < 16 ? unit : Math.max(small, Math.min(unit / 8, Math.round(unit / 9f)) * 8);
        }

        private void line(Slot slot, String text, int size, int left, int right, int y, int align, Color ink) {
            if (text.isBlank() || left >= right) {
                return;
            }
            int span = Math.min(right - left, font.width(text, size));
            int x = left + (right - left - span) * (align + 1) / 2;
            int height = size + unit / 8;
            areas.add(new Area(slot, x, y - height / 2, span, height));
            g.setColor(ink);
            font.draw(g, text, size, left, right, y, align);
        }

        private void bar(BufferedImage icon, int left, int right, int y, String details) {
            int side = Math.min(unit * 3 / 2, Math.max(8, Math.round(unit / 6f) * 8));
            boolean stacked = !signature.isBlank() && !title.isBlank();
            if (icon != null && template == Template.GLASS) {
                g.drawImage(icon, left, y - side / 2, side, side, null);
                left += side + unit / 2;
                icon = null;
            }
            int reserved = Math.min((right - left) / 2, Math.max(font.width(caption, small),
                    font.width(details, small)));
            int start = right - reserved;
            int end = start - unit;
            if (icon != null) {
                int badgeX = start - unit * 3 / 2 - side / 2;
                if (reserved == 0) {
                    badgeX = right - side;
                } else {
                    g.setColor(palette.text());
                    g.fillRect(start - unit / 2, y - unit / 2, Math.max(1, unit / 28), unit);
                }
                g.drawImage(icon, badgeX, y - side / 2, side, side, null);
                end = badgeX - unit / 2;
            }
            line(Slot.HEADING, title, large, left, end, stacked ? y - unit * 2 / 5 : y, -1, palette.text());
            line(Slot.SIGNATURE, signature, small, left, end, stacked ? y + unit / 2 : y, -1, palette.text());
            line(Slot.CAPTION, caption, small, start, right, details.isBlank() ? y : y + unit / 3, 1, palette.text());
            line(Slot.CAPTION, details, small, start, right, caption.isBlank() ? y : y - unit / 3, 1, palette.text());
        }

        private void centered(BufferedImage icon, int w, int y, String details) {
            int group = title.isBlank() ? 0 : Math.min(w - 5 * unit, font.width(title, large));
            int baseline = y - unit / 2;
            int start = (w - group) / 2;
            if (icon != null) {
                start += unit * 3 / 4;
                int x = title.isBlank() ? (w - unit) / 2 : start - unit * 3 / 2;
                g.drawImage(icon, x, baseline - unit / 2, unit, unit, null);
            }
            line(Slot.HEADING, title, large, start, start + group, baseline, 0, palette.text());
            String sub = details.isBlank() ? caption : caption + "  " + details;
            int y2 = y + unit * 2 / 3;
            if (signature.isBlank() || sub.isBlank()) {
                line(Slot.SIGNATURE, signature, small, unit, w - unit, y2, 0, palette.text());
                line(Slot.CAPTION, sub, small, unit, w - unit, y2, 0, palette.text());
                return;
            }
            int a = Math.min(w / 2 - unit * 2, font.width(signature, small));
            int b = Math.min(w / 2 - unit * 2, font.width(sub, small));
            int mid = (w + a - b) / 2;
            line(Slot.SIGNATURE, signature, small, unit, mid - unit / 2, y2, 1, palette.text());
            int dot = Math.max(1, unit / 9);
            g.fillRect(mid - dot / 2, y2 - dot / 2, dot, dot);
            line(Slot.CAPTION, sub, small, mid + unit / 2, w - unit, y2, -1, palette.text());
        }

        private void print(BufferedImage icon, int w, int y, String details) {
            int left = unit;
            if (icon != null) {
                g.drawImage(icon, left, y - unit, 2 * unit, 2 * unit, null);
                left += unit * 5 / 2;
            }
            int end = w - unit;
            int split = end - Math.min((end - left) / 2, font.width(caption, small));
            line(Slot.HEADING, title, unit, left, end, y - unit / 2, -1, palette.text());
            line(Slot.SIGNATURE, signature, small, left, split - unit / 2, y + unit * 2 / 3, -1, palette.text());
            line(Slot.CAPTION, caption, small, split, end, y + unit * 2 / 3, 1, palette.text());
            line(Slot.CAPTION, details, small, left, end, y + unit * 4 / 3, 1, palette.text());
        }

        private void stamp(BufferedImage icon, int w, int h, Photo photo, String details) {
            if (template == Template.CCD) {
                String date = caption.equals(time(photo))
                        ? "'" + photo.taken().format(DateTimeFormatter.ofPattern("yy MM dd")) : caption;
                g.setColor(new Color(0x8b350a));
                font.draw(g, date, large, unit, w - unit + 2, h - unit + 2, 1);
                line(Slot.CAPTION, date, large, unit, w - unit, h - unit, 1, new Color(0xffb154));
                return;
            }
            String sub = details.isBlank() ? caption : caption + "  " + details;
            int side = icon == null ? 0 : unit * 3 / 2;
            int gap = unit / 2;
            int widest = Math.max(font.width(title, large), Math.max(font.width(signature, small), font.width(sub, small)));
            int span = Math.min(w - unit * 2, widest + side + gap * 2);
            int height = (signature.isBlank() ? 5 : 7) * unit / 2;
            int x = corner % 2 == 0 ? unit : w - unit - span;
            int y = corner < 2 ? unit : h - unit - height;
            g.setColor(new Color(0, 0, 0, 100));
            g.fillRect(x + 2, y + 2, span, height);
            g.setColor(palette.background());
            g.fillRect(x, y, span, height);
            if (icon != null) {
                g.drawImage(icon, x + gap, y + (height - unit) / 2, unit, unit, null);
            }
            int left = x + gap + side;
            int right = x + span - gap;
            line(Slot.HEADING, title, large, left, right, y + large, -1, palette.text());
            line(Slot.SIGNATURE, signature, small, left, right, y + height / 2, -1, palette.text());
            line(Slot.CAPTION, sub, small, left, right, y + height - small - unit / 5, -1, palette.text());
        }
    }
}
