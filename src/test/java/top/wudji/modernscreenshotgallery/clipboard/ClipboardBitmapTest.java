package top.wudji.modernscreenshotgallery.clipboard;

import org.junit.jupiter.api.Test;

import java.awt.image.BufferedImage;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

class ClipboardBitmapTest {
    @Test
    void writesStandardBottomUpBgrWithAlignedRows() {
        var image = new BufferedImage(3, 2, BufferedImage.TYPE_INT_ARGB);
        image.setRGB(0, 0, 0xffff0000);
        image.setRGB(1, 0, 0xff00ff00);
        image.setRGB(2, 0, 0xff0000ff);
        image.setRGB(0, 1, 0xff123456);
        image.setRGB(1, 1, 0xffabcdef);
        image.setRGB(2, 1, 0xff334455);
        var dib = new ClipboardBitmap(image);
        var buffer = ByteBuffer.allocate(dib.size()).order(ByteOrder.LITTLE_ENDIAN);
        dib.write(buffer);
        assertEquals(64, dib.size());
        assertEquals(40, buffer.getInt(0));
        assertEquals(3, buffer.getInt(4));
        assertEquals(2, buffer.getInt(8));
        assertEquals(1, buffer.getShort(12));
        assertEquals(24, buffer.getShort(14));
        assertEquals(0, buffer.getInt(16));
        assertEquals(24, buffer.getInt(20));
        byte[] rows = new byte[24];
        buffer.get(40, rows);
        assertArrayEquals(new byte[]{
                0x56, 0x34, 0x12, (byte) 0xef, (byte) 0xcd, (byte) 0xab, 0x55, 0x44, 0x33, 0, 0, 0,
                0, 0, -1, 0, -1, 0, -1, 0, 0, 0, 0, 0
        }, rows);
    }
}
