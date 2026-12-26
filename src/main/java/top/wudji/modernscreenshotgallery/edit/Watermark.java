package top.wudji.modernscreenshotgallery.edit;

import top.wudji.modernscreenshotgallery.library.CaptureInfo;
import top.wudji.modernscreenshotgallery.library.Images;
import top.wudji.modernscreenshotgallery.library.Photo;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.awt.image.ConvolveOp;
import java.awt.image.Kernel;
import java.time.format.DateTimeFormatter;

public record Watermark(Template template, Palette.Mode mode, Badge badge, String title, String signature,
                        int corner, boolean graphics, boolean biome, boolean world, boolean coordinates) {
    public enum Template {
        FLAGSHIP_BAR, FRAME, GLASS, POLAROID, FILM, CCD, CORNER
    }

    public enum Badge {
        PLAYER_HEAD, GRASS, REDSTONE, EMERALD, CAMERA, NONE
    }

    public BufferedImage apply(BufferedImage image, Photo photo, BufferedImage icon) {
        int width = image.getWidth();
        int height = image.getHeight();
        int unit = Math.max(1, Math.min(width / 36, height / 18));
        boolean overlay = template == Template.CCD || template == Template.CORNER;
        int padding = switch (template) {
            case FRAME, POLAROID -> unit;
            case GLASS -> 2 * unit;
            default -> 0;
        };
        int top = template == Template.FILM ? unit : padding;
        int footer = switch (template) {
            case FLAGSHIP_BAR -> Math.max(unit * 2, height / 9);
            case POLAROID -> unit * 5;
            case FILM, FRAME, GLASS -> unit * 4;
            default -> 0;
        };
        int w = width + padding * 2;
        int h = height + top + footer;
        var output = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        var g = output.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
        Palette palette = Palette.extract(image, template == Template.FILM ? Palette.Mode.BLACK : mode);
        g.setColor(palette.background());
        g.fillRect(0, 0, w, h);
        if (template == Template.GLASS) {
            glass(g, image, w, h, padding, palette.background());
        }
        g.drawImage(image, padding, top, null);
        g.setClip(null);
        if (template == Template.FILM) {
            g.setColor(new Color(0xdad3c6));
            for (int x = unit / 2; x < width - unit; x += unit * 2) {
                g.fillRoundRect(x, unit / 4, unit, unit / 2, unit / 5, unit / 5);
                g.fillRoundRect(x, h - unit * 3 / 4, unit, unit / 2, unit / 5, unit / 5);
            }
        }
        String time = photo.taken().format(DateTimeFormatter.ofPattern("yyyy.MM.dd  HH:mm"));
        var info = photo.info();
        String details = new CaptureInfo(graphics ? info.graphics() : null, biome ? info.biome() : null,
                world ? info.world() : null, coordinates ? info.coordinates() : null).describe();
        String subtitle = details.isEmpty() ? time : time + "   /   " + details;
        if (overlay) {
            stamp(g, photo, icon, unit, w, h, subtitle, palette);
        } else {
            int y = top + height + (template == Template.FILM ? footer * 3 / 8 : footer / 2);
            footer(g, icon, unit, width, padding, y, subtitle, palette);
        }
        g.dispose();
        return output;
    }

    private void footer(Graphics2D g, BufferedImage icon, int unit, int width, int x, int y, String subtitle,
                        Palette palette) {
        int left = x + unit;
        int right = x + width - unit;
        String heading = title.isBlank() ? signature : title;
        String note = title.isBlank() ? "" : signature;
        g.setColor(palette.text());
        if (template == Template.FRAME || template == Template.GLASS) {
            if (icon != null) {
                g.drawImage(icon, x + width / 2 - unit / 2, y - unit * 7 / 4, unit, unit, null);
            }
            String line = note.isBlank() ? heading : heading + "   ·   " + note;
            fit(g, line, unit, left, right, y + unit / 3, 0, true);
            fit(g, subtitle, unit * 2 / 3, left, right, y + unit * 5 / 4, 0, false);
            return;
        }
        if (template == Template.POLAROID) {
            fit(g, heading, unit * 5 / 4, left, right, y - unit / 2, -1, true);
            fit(g, note, unit * 3 / 4, left, right - unit, y + unit * 2 / 3, -1, false);
            heading = "";
            y += unit * 3 / 2;
        }
        int split = heading.isBlank() ? left : x + width * 44 / 100;
        if (!heading.isBlank()) {
            fit(g, heading, unit, left, split - unit / 2, y + (note.isBlank() ? unit / 3 : 0), -1, true);
            fit(g, note, unit * 2 / 3, left, split - unit / 2, y + unit * 3 / 4, -1, false);
        }
        int start = split;
        if (icon != null) {
            int side = unit * 5 / 4;
            Font caption = new Font(Font.SANS_SERIF, Font.PLAIN, unit * 3 / 4);
            int textWidth = g.getFontMetrics(caption).stringWidth(subtitle);
            start = Math.max(split, right - side - unit - textWidth);
            g.drawImage(icon, start, y - side / 2, side, side, null);
            start += side + unit / 2;
        }
        if (icon != null || !heading.isBlank()) {
            g.setColor(palette.accent());
            g.fillRect(start, y - unit / 2, Math.max(1, unit / 18), unit);
        }
        g.setColor(palette.text());
        fit(g, subtitle, unit * 3 / 4, start + unit / 2, right, y + unit / 4, 1, false);
    }

    private void stamp(Graphics2D g, Photo photo, BufferedImage icon, int unit, int w, int h, String text,
                       Palette palette) {
        if (template == Template.CCD) {
            String date = "'" + photo.taken().format(DateTimeFormatter.ofPattern("yy MM dd"));
            g.setFont(new Font(Font.MONOSPACED, Font.BOLD, unit));
            int x = w - unit - g.getFontMetrics().stringWidth(date);
            for (int i = 5; i > 0; i--) {
                g.setColor(new Color(255, 85, 0, 45));
                g.drawString(date, x + i, h - unit);
            }
            g.setColor(new Color(0xffaa48));
            g.drawString(date, x, h - unit);
            return;
        }
        int span = Math.min(w - 2 * unit, unit * (text.length() > 20 ? 22 : 11));
        int x = corner % 2 == 0 ? unit : w - unit - span;
        int y = corner < 2 ? unit : h - unit * 3;
        g.setColor(new Color(0, 0, 0, 100));
        g.fillRoundRect(x + 2, y + 2, span, 2 * unit, unit / 2, unit / 2);
        g.setColor(palette.background());
        g.fillRoundRect(x, y, span, 2 * unit, unit / 2, unit / 2);
        if (icon != null) {
            g.drawImage(icon, x + unit / 2, y + unit / 2, unit, unit, null);
        }
        g.setColor(palette.text());
        fit(g, text, unit * 3 / 4, x + (icon == null ? unit / 2 : unit * 2),
                x + span - unit / 2, y + unit * 5 / 4, 0, false);
    }

    private static void fit(Graphics2D g, String text, int size, int left, int right, int baseline,
                            int align, boolean bold) {
        if (text.isBlank() || left >= right) {
            return;
        }
        Font font = new Font(Font.SANS_SERIF, bold ? Font.BOLD : Font.PLAIN, Math.max(1, size));
        int width = g.getFontMetrics(font).stringWidth(text);
        if (width > right - left) {
            font = font.deriveFont(Math.max(1f, size * (float) (right - left) / width));
        }
        g.setFont(font);
        width = g.getFontMetrics().stringWidth(text);
        g.clipRect(left, 0, right - left, Integer.MAX_VALUE / 2);
        g.drawString(text, left + (right - left - width) * (align + 1) / 2, baseline);
        g.setClip(null);
    }

    private static void glass(Graphics2D g, BufferedImage image, int w, int h, int padding, Color background) {
        BufferedImage small = Images.scale(image, 96);
        float[] kernel = {1, 4, 6, 4, 1};
        for (int i = 0; i < kernel.length; i++) {
            kernel[i] /= 16;
        }
        if (small.getWidth() >= 5 && small.getHeight() >= 5) {
            small = new ConvolveOp(new Kernel(5, 1, kernel), ConvolveOp.EDGE_NO_OP, null).filter(small, null);
            small = new ConvolveOp(new Kernel(1, 5, kernel), ConvolveOp.EDGE_NO_OP, null).filter(small, null);
        }
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.drawImage(small, 0, 0, w, h, null);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        g.setColor(new Color(background.getRGB() & 0xffffff | 0x99000000, true));
        g.fillRect(0, 0, w, h);
        g.setColor(background);
        g.fillRect(0, h - 2 * padding, w, 2 * padding);
        for (int i = 1; i <= 8; i++) {
            int margin = i * padding / 36;
            g.setColor(new Color(0, 0, 0, 12));
            g.fillRoundRect(padding - margin, padding, image.getWidth() + 2 * margin,
                    image.getHeight() + 2 * margin, padding / 2, padding / 2);
        }
        g.setClip(new RoundRectangle2D.Float(padding, padding, image.getWidth(), image.getHeight(),
                padding / 2f, padding / 2f));
    }
}
