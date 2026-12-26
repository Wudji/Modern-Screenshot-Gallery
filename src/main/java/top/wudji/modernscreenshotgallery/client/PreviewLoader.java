package top.wudji.modernscreenshotgallery.client;

import top.wudji.modernscreenshotgallery.library.Images;
import top.wudji.modernscreenshotgallery.library.Photo;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Path;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.Executor;
import java.util.function.Function;

final class PreviewLoader {
    private static final int MAX_EDGE = 8192;
    private static final int PREFETCH_PIXELS = 8 * 1024 * 1024;

    record Frame(Photo photo, PhotoTexture.Pixels pixels) {
    }

    private final Executor workers;
    private final Function<BufferedImage, PhotoTexture.Pixels> prepare;
    private Path neighbor;
    private CompletableFuture<Frame> ahead;
    private CompletableFuture<Frame> pending;

    PreviewLoader(Executor workers, Function<BufferedImage, PhotoTexture.Pixels> prepare) {
        this.workers = workers;
        this.prepare = prepare;
    }

    void prefetch(Path path) {
        clear();
        neighbor = path;
        ahead = CompletableFuture.supplyAsync(() -> {
            try {
                Photo photo = Photo.load(path);
                var image = Images.readIfFits(path, MAX_EDGE, PREFETCH_PIXELS);
                return image == null ? null : new Frame(photo, prepare.apply(image));
            } catch (IOException | RuntimeException unavailable) {
                // Retry on demand. An unreadable neighbor must not interrupt the displayed photo.
                return null;
            }
        }, workers);
    }

    void load(Path path) {
        if (path.equals(neighbor)) {
            neighbor = null;
            pending = ahead.thenApplyAsync(frame -> read(path, frame), workers);
        } else {
            clear();
            pending = CompletableFuture.supplyAsync(() -> read(path, null), workers);
        }
    }

    Frame poll() {
        if (pending == null || !pending.isDone()) {
            return null;
        }
        try {
            return pending.getNow(null);
        } finally {
            clear();
        }
    }

    private Frame read(Path path, Frame cached) {
        try {
            Photo current = Photo.load(path);
            if (cached != null && current.equals(cached.photo())) {
                return cached;
            }
            return new Frame(current, prepare.apply(Images.read(path, MAX_EDGE)));
        } catch (IOException error) {
            throw new CompletionException(error);
        }
    }

    void clear() {
        neighbor = null;
        if (pending != null) {
            pending.cancel(false);
            pending = null;
        }
        if (ahead != null) {
            ahead.cancel(false);
            ahead = null;
        }
    }
}
