package top.wudji.modernscreenshotgallery.edit;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;
import java.util.zip.ZipInputStream;

/** Rasterizes the game's 8px Latin sheet and 16px Unifont rows on a shared 16-unit grid. */
public final class PixelFont {
    private record Glyph(int width, int[] rows) {
    }

    private final Map<Integer, Glyph> glyphs = new HashMap<>();
    private final int[] offsets = new int[65536];
    private byte[] unicode = new byte[0];

    public PixelFont(BufferedImage sheet) {
        int size = sheet.getWidth() / 16;
        for (int code = 33; code < 127; code++) {
            int[] rows = new int[16];
            int width = 0;
            for (int y = 0; y < 8; y++) {
                for (int x = 0; x < 8; x++) {
                    int px = (code % 16) * size + x * size / 8;
                    int py = (code / 16) * size + y * size / 8;
                    if (sheet.getRGB(px, py) >>> 24 >= 128) {
                        rows[y * 2] |= 3 << (14 - 2 * x);
                        width = Math.max(width, (x + 1) * 2);
                    }
                }
                rows[y * 2 + 1] = rows[y * 2];
            }
            glyphs.put(code, new Glyph(width, rows));
        }
        glyphs.put(32, new Glyph(6, new int[16]));
    }

    // Index the hex file once; expand only glyphs actually used by the caption.
    public void readUnicode(InputStream source) throws IOException {
        try (var zip = new ZipInputStream(source)) {
            for (var entry = zip.getNextEntry(); entry != null; entry = zip.getNextEntry()) {
                if (entry.getName().endsWith(".hex")) {
                    unicode = zip.readNBytes(16 * 1024 * 1024);
                    break;
                }
            }
        }
        int code = 0;
        boolean prefix = true;
        for (int i = 0; i < unicode.length; i++) {
            int ch = unicode[i];
            if (ch == '\n') {
                prefix = true;
                code = 0;
            } else if (prefix && ch == ':') {
                if (code >= 0 && code < offsets.length) {
                    offsets[code] = i + 1;
                }
                prefix = false;
            } else if (prefix) {
                code = code * 16 + Character.digit(ch, 16);
            }
        }
    }

    private Glyph decode(int code) {
        int offset = code < offsets.length ? offsets[code] : 0;
        int end = offset;
        while (end < unicode.length && unicode[end] > 32 && end - offset < 65) {
            end++;
        }
        int length = end - offset;
        if (offset == 0 || length != 32 && length != 64) {
            return glyphs.get(63);
        }
        int[] rows = new int[16];
        for (int y = 0; y < 16; y++) {
            for (int i = 0; i < length / 16; i++) {
                rows[y] = rows[y] << 4 | Character.digit(unicode[offset++], 16);
            }
            if (length == 32) {
                rows[y] <<= 8;
            }
        }
        return new Glyph(length / 4, rows);
    }

    public synchronized int width(String text, int height) {
        int units = 0;
        for (int i = 0; i < text.length();) {
            int code = text.codePointAt(i);
            units += glyphs.computeIfAbsent(code, this::decode).width + 2;
            i += Character.charCount(code);
        }
        return Math.round(Math.max(0, units - 2) * height / 16f);
    }

    /** Alignment is -1 for left, 0 for center, 1 for right. */
    public synchronized void draw(Graphics2D g, String text, int height, int left, int right, int centerY, int align) {
        if (text.isBlank() || left >= right) {
            return;
        }
        int natural = width(text, 16);
        float scale = Math.min(Math.max(1, height) / 16f, (right - left) / (float) natural);
        int x = left + (right - left - Math.round(natural * scale)) * (align + 1) / 2;
        int y = centerY - Math.round(8 * scale);
        if (scale < 1) {
            // Downsample complete glyphs, not individual strokes, when the caption cannot fit at native size.
            BufferedImage strip = new BufferedImage(Math.min(natural, 65536), 16, BufferedImage.TYPE_INT_ARGB);
            Graphics2D ink = strip.createGraphics();
            ink.setColor(g.getColor());
            paint(ink, text, 0, 0, 1);
            ink.dispose();
            var scaled = (Graphics2D) g.create();
            scaled.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            scaled.drawImage(strip, x, y, Math.max(1, Math.round(natural * scale)),
                    Math.max(1, Math.round(16 * scale)), null);
            scaled.dispose();
        } else {
            paint(g, text, x, y, scale);
        }
    }

    private void paint(Graphics2D g, String text, int x, int y, float scale) {
        int cursor = 0;
        for (int i = 0; i < text.length();) {
            int code = text.codePointAt(i);
            Glyph glyph = glyphs.get(code);
            for (int row = 0; row < 16; row++) {
                int top = Math.round(row * scale);
                int bottom = Math.round((row + 1) * scale);
                for (int bits = glyph.rows[row]; bits != 0; bits &= bits - 1) {
                    int col = cursor + 15 - Integer.numberOfTrailingZeros(bits);
                    int start = Math.round(col * scale);
                    int stop = Math.round((col + 1) * scale);
                    g.fillRect(x + start, y + top, stop - start, bottom - top);
                }
            }
            cursor += glyph.width + 2;
            i += Character.charCount(code);
        }
    }
}
