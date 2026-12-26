package top.wudji.modernscreenshotgallery.clipboard;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

public final class ImageClipboard {
    private ImageClipboard() {
    }

    public static void copy(BufferedImage image, long windowHandle) throws IOException, InterruptedException {
        String system = System.getProperty("os.name").toLowerCase(Locale.ROOT);
        if (system.startsWith("windows")) {
            WindowsClipboard.copy(image, windowHandle);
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
}
