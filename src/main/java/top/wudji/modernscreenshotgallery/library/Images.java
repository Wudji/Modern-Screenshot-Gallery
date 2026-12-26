package top.wudji.modernscreenshotgallery.library;

import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.BufferedInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Locale;
import javax.imageio.ImageIO;
import javax.imageio.stream.MemoryCacheImageInputStream;

public final class Images {
    private Images() {
    }

    public static BufferedImage read(Path path, int limit) throws IOException {
        return readIfFits(path, limit, Long.MAX_VALUE);
    }

    /** Returns null before decoding when a speculative read would exceed its pixel budget. */
    public static BufferedImage readIfFits(Path path, int limit, long pixelBudget) throws IOException {
        try (var stream = new BufferedInputStream(Files.newInputStream(path), 65536);
             var input = new MemoryCacheImageInputStream(stream)) {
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
                if ((long) width * height > pixelBudget) {
                    return null;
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

    public static void export(Photo photo, Path directory) throws IOException {
        String extension = photo.name().substring(photo.stem().length() + 1).toLowerCase(Locale.ROOT);
        BufferedImage image = read(photo.path(), Integer.MAX_VALUE);
        try (var out = Files.newOutputStream(directory.resolve(photo.name()), StandardOpenOption.CREATE_NEW)) {
            if (!ImageIO.write(image, extension, out)) {
                throw new IOException("Could not export " + photo.name());
            }
        }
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
