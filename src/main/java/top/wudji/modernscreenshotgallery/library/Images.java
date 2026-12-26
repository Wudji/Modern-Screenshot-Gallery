package top.wudji.modernscreenshotgallery.library;

import javax.imageio.ImageIO;
import javax.imageio.stream.FileImageInputStream;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

import static java.nio.charset.StandardCharsets.UTF_8;
import static top.wudji.modernscreenshotgallery.ModernScreenshotGallery.LOGGER;

public final class Images {
    private Images() {
    }

    public static BufferedImage read(Path path, int limit) throws IOException {
        try (var input = new FileImageInputStream(path.toFile())) {
            var readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) {
                throw new IOException("Unsupported image " + path);
            }
            var reader = readers.next();
            try {
                reader.setInput(input, true, true);
                int width = reader.getWidth(0);
                int height = reader.getHeight(0);
                if ((long) width * height > 100_000_000L) {
                    throw new IOException("Image exceeds 100 megapixels");
                }
                int step = Math.max(1, Math.max(width, height) / limit);
                var params = reader.getDefaultReadParam();
                params.setSourceSubsampling(step, step, 0, 0);
                return scale(reader.read(0, params), limit);
            } finally {
                reader.dispose();
            }
        }
    }

    public static BufferedImage scale(BufferedImage image, int limit) {
        double ratio = (double) limit / Math.max(image.getWidth(), image.getHeight());
        if (ratio >= 1) {
            return image;
        }
        int width = Math.max(1, (int) Math.round(image.getWidth() * ratio));
        int height = Math.max(1, (int) Math.round(image.getHeight() * ratio));
        BufferedImage output = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        var graphics = output.createGraphics();
        graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        graphics.drawImage(image, 0, 0, width, height, null);
        graphics.dispose();
        return output;
    }

    public static BufferedImage thumbnail(Photo photo, boolean cache) throws IOException {
        if (!cache) {
            return read(photo.path(), 360);
        }
        String key = photo.name() + ":" + photo.modified() + ":" + photo.bytes();
        Path folder = photo.path().resolveSibling(".msg_cache");
        Path path = folder.resolve(UUID.nameUUIDFromBytes(key.getBytes(UTF_8)) + ".png");
        if (Files.exists(path)) {
            try {
                return read(path, 360);
            } catch (IOException error) {
                LOGGER.warn("Rebuilding broken thumbnail {}", path, error);
            }
        }
        BufferedImage image = read(photo.path(), 360);
        try {
            Files.createDirectories(folder);
            ImageIO.write(image, "png", path.toFile());
        } catch (IOException error) {
            LOGGER.warn("Could not cache thumbnail {}", path, error);
        }
        return image;
    }

    public static Path saveCopy(Photo photo, BufferedImage image) throws IOException {
        Path temp = Files.createTempFile(photo.path().getParent(), ".edit-", ".tmp");
        try {
            ImageIO.write(image, "png", temp.toFile());
            String base = photo.stem() + "_edited";
            Path target = photo.path().resolveSibling(base + ".png");
            for (int i = 2; Files.exists(target); i++) {
                target = photo.path().resolveSibling(base + "_" + i + ".png");
            }
            return Files.move(temp, target);
        } finally {
            Files.deleteIfExists(temp);
        }
    }
}
