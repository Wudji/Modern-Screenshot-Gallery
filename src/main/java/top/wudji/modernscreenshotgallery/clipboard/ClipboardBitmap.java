package top.wudji.modernscreenshotgallery.clipboard;

import java.awt.image.BufferedImage;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

final class ClipboardBitmap {
    private static final int HEADER = 40;
    private final BufferedImage image;
    private final int stride;

    ClipboardBitmap(BufferedImage image) {
        this.image = image;
        stride = (image.getWidth() * 3 + 3) & ~3;
    }

    int size() {
        return HEADER + stride * image.getHeight();
    }

    void write(ByteBuffer target) {
        int width = image.getWidth();
        int height = image.getHeight();
        target.order(ByteOrder.LITTLE_ENDIAN);
        target.putInt(HEADER).putInt(width).putInt(height).putShort((short) 1).putShort((short) 24);
        target.putInt(0).putInt(stride * height).putLong(0).putLong(0);

        // Positive DIB height means the first row is the bottom of the image.
        int[] pixels = new int[width];
        byte[] row = new byte[stride];
        for (int y = height - 1; y >= 0; y--) {
            image.getRGB(0, y, width, 1, pixels, 0, width);
            int offset = 0;
            for (int pixel : pixels) {
                row[offset++] = (byte) pixel;
                row[offset++] = (byte) (pixel >>> 8);
                row[offset++] = (byte) (pixel >>> 16);
            }
            target.put(row);
        }
    }
}
