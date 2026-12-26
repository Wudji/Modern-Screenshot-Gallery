package top.wudji.modernscreenshotgallery.library;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

import static top.wudji.modernscreenshotgallery.ModernScreenshotGallery.LOGGER;

public record Photo(Path path, long modified, long bytes, CaptureInfo info) {
    private static final DateTimeFormatter FILE_DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd_HH.mm.ss");

    public static List<Photo> scan(Path folder) throws IOException {
        List<Photo> photos = new ArrayList<>();
        try (var files = Files.newDirectoryStream(Files.createDirectories(folder))) {
            for (Path file : files) {
                String name = file.getFileName().toString().toLowerCase(Locale.ROOT);
                if (!name.matches(".+\\.(png|jpe?g|bmp)") || !Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS)) {
                    continue;
                }
                try {
                    photos.add(load(file));
                } catch (IOException error) {
                    LOGGER.warn("Could not read {}", file, error);
                }
            }
        }
        return photos;
    }

    public static Photo load(Path path) throws IOException {
        var attributes = Files.readAttributes(path, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
        if (!attributes.isRegularFile()) {
            throw new IOException("Not a screenshot file");
        }
        CaptureInfo info = path.toString().toLowerCase(Locale.ROOT).endsWith(".png") ? PngMetadata.read(path) : null;
        return new Photo(path, attributes.lastModifiedTime().toMillis(), attributes.size(),
                Objects.requireNonNullElse(info, CaptureInfo.EMPTY));
    }

    public String name() {
        return path.getFileName().toString();
    }

    public String stem() {
        return name().substring(0, name().lastIndexOf('.'));
    }

    public LocalDateTime taken() {
        if (name().length() >= 19) {
            try {
                return LocalDateTime.parse(name().substring(0, 19), FILE_DATE);
            } catch (DateTimeParseException ignored) {
                // Renamed and imported images use the filesystem timestamp.
            }
        }
        return LocalDateTime.ofInstant(Instant.ofEpochMilli(modified), ZoneId.systemDefault());
    }

    public Path rename(String title) throws IOException {
        String trimmed = title.strip();
        if (trimmed.isEmpty() || trimmed.matches(".*[\\\\/:*?\"<>|\\p{Cntrl}].*") || trimmed.startsWith(".")) {
            throw new IOException("Invalid screenshot name");
        }
        return Files.move(path, path.resolveSibling(trimmed + name().substring(stem().length())));
    }
}
