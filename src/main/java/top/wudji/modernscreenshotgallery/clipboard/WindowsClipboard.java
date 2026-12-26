package top.wudji.modernscreenshotgallery.clipboard;

import com.sun.jna.Native;
import com.sun.jna.Pointer;
import com.sun.jna.WString;
import com.sun.jna.win32.StdCallLibrary;

import javax.imageio.ImageIO;
import javax.imageio.stream.MemoryCacheImageOutputStream;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.function.Consumer;

final class WindowsClipboard {
    private static final int CF_DIB = 8;
    private static final int GMEM_MOVEABLE = 2;
    private static final User32 USER = Native.load("user32", User32.class);
    private static final Kernel32 KERNEL = Native.load("kernel32", Kernel32.class);

    private WindowsClipboard() {
    }

    static void copy(BufferedImage image, long windowHandle) throws IOException, InterruptedException {
        if (windowHandle == 0) {
            throw new IOException("Missing game window for clipboard");
        }
        int pngFormat = USER.RegisterClipboardFormatW(new WString("PNG"));
        if (pngFormat == 0) {
            throw new IOException("Cannot register PNG clipboard format");
        }
        var buffer = new ByteArrayOutputStream();
        try (var output = new MemoryCacheImageOutputStream(buffer)) {
            if (!ImageIO.write(image, "png", output)) {
                throw new IOException("PNG encoder unavailable");
            }
        }
        var bitmap = new ClipboardBitmap(image);
        try (var png = new Block(buffer.size()); var dib = new Block(bitmap.size())) {
            png.write(target -> target.put(buffer.toByteArray()));
            dib.write(bitmap::write);
            // Prepare both formats before opening the system clipboard.
            open(new Pointer(windowHandle));
            try {
                if (!USER.EmptyClipboard()) {
                    throw new IOException("Cannot empty clipboard");
                }
                png.publish(pngFormat);
                dib.publish(CF_DIB);
                if (USER.GetClipboardData(pngFormat) == null || USER.GetClipboardData(CF_DIB) == null) {
                    throw new IOException("Clipboard image unavailable");
                }
            } finally {
                USER.CloseClipboard();
            }
        }
    }

    private static void open(Pointer owner) throws InterruptedException, IOException {
        for (int attempt = 0; attempt < 8; attempt++) {
            if (USER.OpenClipboard(owner)) {
                return;
            }
            Thread.sleep(20);
        }
        throw new IOException("Clipboard busy");
    }

    private static final class Block implements AutoCloseable {
        private final int size;
        private Pointer handle;

        Block(int size) throws IOException {
            this.size = size;
            handle = KERNEL.GlobalAlloc(GMEM_MOVEABLE, size);
            if (handle == null) {
                throw new IOException("Cannot allocate clipboard data");
            }
        }

        void write(Consumer<ByteBuffer> writer) throws IOException {
            Pointer address = KERNEL.GlobalLock(handle);
            if (address == null) {
                throw new IOException("Cannot lock clipboard data");
            }
            try {
                writer.accept(address.getByteBuffer(0, size));
            } finally {
                KERNEL.GlobalUnlock(handle);
            }
        }

        void publish(int format) throws IOException {
            if (USER.SetClipboardData(format, handle) == null) {
                throw new IOException("Cannot set clipboard format " + format);
            }
            handle = null; // Windows owns the block after a successful transfer.
        }

        @Override
        public void close() {
            if (handle != null) {
                KERNEL.GlobalFree(handle);
            }
        }
    }

    private interface User32 extends StdCallLibrary {
        int RegisterClipboardFormatW(WString name);
        boolean OpenClipboard(Pointer owner);
        boolean EmptyClipboard();
        Pointer SetClipboardData(int format, Pointer data);
        Pointer GetClipboardData(int format);
        boolean CloseClipboard();
    }

    private interface Kernel32 extends StdCallLibrary {
        Pointer GlobalAlloc(int flags, long bytes);
        Pointer GlobalLock(Pointer memory);
        boolean GlobalUnlock(Pointer memory);
        Pointer GlobalFree(Pointer memory);
    }
}
