package top.wudji.modernscreenshotgallery.edit;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.util.List;

public record CanvasEdit(Tool tool, List<Point> points, int color, int size, String text) {
    public enum Tool {
        PEN, ARROW, BOX, OVAL, TEXT, MOSAIC, CROP, ROTATE, FLIP_X, FLIP_Y
    }

    public record Point(double x, double y) {
    }

    public CanvasEdit {
        points = List.copyOf(points);
    }

    public boolean annotation() {
        return switch (tool) {
            case CROP, ROTATE, FLIP_X, FLIP_Y -> false;
            default -> true;
        };
    }

    public BufferedImage apply(BufferedImage image) {
        if (tool == Tool.ROTATE || tool == Tool.FLIP_X || tool == Tool.FLIP_Y) {
            return transform(image);
        }
        int width = image.getWidth();
        int height = image.getHeight();
        int x = Math.min(width - 1, (int) (points.get(0).x * width));
        int y = Math.min(height - 1, (int) (points.get(0).y * height));
        int endX = (int) (points.get(points.size() - 1).x * width);
        int endY = (int) (points.get(points.size() - 1).y * height);
        int left = Math.min(x, endX);
        int top = Math.min(y, endY);
        int w = Math.max(1, Math.abs(x - endX));
        int h = Math.max(1, Math.abs(y - endY));
        int stroke = Math.max(1, Math.round(size * Math.min(width, height) / 500f));
        if (tool == Tool.CROP) {
            return image.getSubimage(left, top, w, h);
        }
        if (tool == Tool.MOSAIC) {
            mosaic(image, left, top, w, h, Math.max(4, stroke * 4));
            return image;
        }
        Graphics2D graphics = image.createGraphics();
        graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        graphics.setColor(new Color(color));
        graphics.setStroke(new BasicStroke(stroke, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        switch (tool) {
            case PEN -> {
                Path2D line = new Path2D.Float();
                line.moveTo(x, y);
                for (Point point : points) {
                    line.lineTo(point.x * width, point.y * height);
                }
                graphics.draw(line);
            }
            case BOX -> graphics.drawRect(left, top, w, h);
            case OVAL -> graphics.drawOval(left, top, w, h);
            case ARROW -> {
                double distance = Math.hypot(endX - x, endY - y);
                double head = Math.min(stroke * 5, distance * .8);
                double radius = Math.min(stroke / 2.0, head / 4);
                graphics.translate(endX, endY);
                graphics.rotate(Math.atan2(endY - y, endX - x));
                // A single silhouette keeps the round cap at the tail only.
                var arrow = new Path2D.Double();
                arrow.moveTo(0, 0);
                arrow.lineTo(-head, head / 2);
                arrow.lineTo(-head, radius);
                arrow.lineTo(-distance, radius);
                double tail = -distance - 4 * radius / 3;
                arrow.curveTo(tail, radius, tail, -radius, -distance, -radius);
                arrow.lineTo(-head, -radius);
                arrow.lineTo(-head, -head / 2);
                arrow.closePath();
                graphics.fill(arrow);
            }
            case TEXT -> {
                graphics.setFont(new Font(Font.SANS_SERIF, Font.BOLD, Math.max(8, stroke * 5)));
                var metrics = graphics.getFontMetrics();
                int labelWidth = metrics.stringWidth(text) + stroke * 2;
                x = Math.max(0, Math.min(x, width - labelWidth));
                y = Math.max(0, Math.min(y, height - metrics.getHeight()));
                graphics.setColor(new Color(0, 0, 0, 155));
                graphics.fillRect(x, y, labelWidth, metrics.getHeight());
                graphics.setColor(new Color(color));
                graphics.drawString(text, x + stroke, y + metrics.getAscent());
            }
        }
        graphics.dispose();
        return image;
    }

    private BufferedImage transform(BufferedImage image) {
        int w = image.getWidth();
        int h = image.getHeight();
        boolean rotate = tool == Tool.ROTATE;
        var output = new BufferedImage(rotate ? h : w, rotate ? w : h, BufferedImage.TYPE_INT_ARGB);
        var graphics = output.createGraphics();
        if (rotate) {
            graphics.translate(h, 0);
            graphics.rotate(Math.PI / 2);
        } else {
            graphics.translate(tool == Tool.FLIP_X ? w : 0, tool == Tool.FLIP_Y ? h : 0);
            graphics.scale(tool == Tool.FLIP_X ? -1 : 1, tool == Tool.FLIP_Y ? -1 : 1);
        }
        graphics.drawImage(image, 0, 0, null);
        graphics.dispose();
        return output;
    }

    private static void mosaic(BufferedImage image, int left, int top, int w, int h, int step) {
        Graphics2D graphics = image.createGraphics();
        for (int y = top; y < top + h; y += step) {
            for (int x = left; x < left + w; x += step) {
                int bw = Math.min(step, left + w - x);
                int bh = Math.min(step, top + h - y);
                graphics.setColor(new Color(image.getRGB(x + bw / 2, y + bh / 2)));
                graphics.fillRect(x, y, bw, bh);
            }
        }
        graphics.dispose();
    }
}
