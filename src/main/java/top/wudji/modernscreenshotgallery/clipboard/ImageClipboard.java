package top.wudji.modernscreenshotgallery.clipboard;

import com.sun.jna.Native;
import com.sun.jna.Pointer;
import com.sun.jna.win32.StdCallLibrary;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

public final class ImageClipboard {
    private ImageClipboard() {
    }

    public static void copy(BufferedImage image) throws IOException, InterruptedException {
        String system = System.getProperty("os.name").toLowerCase(Locale.ROOT);
        if (system.startsWith("windows")) {
            copyBitmap(image);
        } else if (system.startsWith("mac")) {
            var file = Files.createTempFile("gallery", ".png");
            try {
                ImageIO.write(image, "png", file.toFile());
                String script = "on run argv\nset the clipboard to (read (POSIX file (item 1 of argv)) "
                        + "as «class PNGf»)\nend run";
                await(new ProcessBuilder("osascript", "-e", script, file.toString()).start());
            } finally {
                Files.deleteIfExists(file);
            }
        } else {
            Process process = System.getenv("WAYLAND_DISPLAY") != null
                    ? new ProcessBuilder("wl-copy", "-t", "image/png").start()
                    : new ProcessBuilder("xclip", "-selection", "clipboard", "-t", "image/png", "-i").start();
            try (var out = process.getOutputStream()) {
                ImageIO.write(image, "png", out);
            }
            await(process);
        }
    }

    private static void await(Process process) throws InterruptedException, IOException {
        if (!process.waitFor(15, TimeUnit.SECONDS)) {
            process.destroyForcibly();
            throw new IOException("Clipboard timeout");
        }
        if (process.exitValue() != 0) {
            throw new IOException("Clipboard unavailable");
        }
    }

    private interface User32 extends StdCallLibrary {
        Pointer GetForegroundWindow();
        boolean OpenClipboard(Pointer owner);
        boolean EmptyClipboard();
        Pointer SetClipboardData(int format, Pointer data);
        boolean CloseClipboard();
    }

    private interface Kernel32 extends StdCallLibrary {
        Pointer GlobalAlloc(int flags, long bytes);
        Pointer GlobalLock(Pointer memory);
        boolean GlobalUnlock(Pointer memory);
        Pointer GlobalFree(Pointer memory);
    }

    private static void copyBitmap(BufferedImage image) throws IOException {
        User32 user = Native.load("user32", User32.class);
        Kernel32 kernel = Native.load("kernel32", Kernel32.class);
        int width = image.getWidth();
        int height = image.getHeight();
        Pointer memory = kernel.GlobalAlloc(0x42, 40L + 4L * width * height);
        if (memory == null) {
            throw new IOException("Cannot allocate clipboard bitmap");
        }
        boolean transferred = false;
        try {
            Pointer data = kernel.GlobalLock(memory);
            if (data == null) {
                throw new IOException("Cannot lock clipboard bitmap");
            }
            try {
                // CF_DIB: BITMAPINFOHEADER followed by top-down BGRA scanlines.
                data.setInt(0, 40);
                data.setInt(4, width);
                data.setInt(8, -height);
                data.setShort(12, (short) 1);
                data.setShort(14, (short) 32);
                int[] row = new int[width];
                for (int y = 0; y < height; y++) {
                    image.getRGB(0, y, width, 1, row, 0, width);
                    data.write(40L + 4L * y * width, row, 0, width);
                }
            } finally {
                kernel.GlobalUnlock(memory);
            }
            if (!user.OpenClipboard(user.GetForegroundWindow())) {
                throw new IOException("Clipboard busy");
            }
            try {
                transferred = user.EmptyClipboard() && user.SetClipboardData(8, memory) != null;
                if (!transferred) {
                    throw new IOException("Could not set clipboard bitmap");
                }
            } finally {
                user.CloseClipboard();
            }
        } finally {
            if (!transferred) {
                kernel.GlobalFree(memory);
            }
        }
    }
}
