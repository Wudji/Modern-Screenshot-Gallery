package top.wudji.modernscreenshotgallery.client;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import top.wudji.modernscreenshotgallery.library.Images;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.concurrent.CompletionException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PreviewLoaderTest {
    @TempDir Path folder;
    private final ArrayDeque<Runnable> queue = new ArrayDeque<>();
    private int prepared;
    private final PreviewLoader loader = new PreviewLoader(queue::add, image -> {
        prepared++;
        return new PhotoTexture.Pixels(image.getWidth(), image.getHeight(), new int[]{image.getRGB(0, 0)});
    });

    private Path screenshot(String name, int width) throws IOException {
        Path path = folder.resolve(name + ".png");
        ImageIO.write(new BufferedImage(width, 12, BufferedImage.TYPE_INT_RGB), "png", path.toFile());
        return path;
    }

    private void drain() {
        while (!queue.isEmpty()) {
            queue.remove().run();
        }
    }

    @Test
    void reusesPreparedPixelsAndKeepsTheFolderClean() throws IOException {
        var path = screenshot("next", 16);
        loader.prefetch(path);
        drain();
        assertEquals(1, prepared);
        var ready = loader.load(path);
        drain();
        assertEquals(path, ready.join().photo().path());
        assertEquals(1, prepared);
        try (var files = Files.list(folder)) {
            assertEquals(1, files.count());
        }
    }

    @Test
    void rapidNavigationSkipsSupersededRequestsAndCancelsOnClose() throws IOException {
        var first = screenshot("first", 12);
        var last = screenshot("last", 16);
        loader.prefetch(first);
        var skipped = loader.load(first);
        for (int i = 0; i < 60; i++) {
            loader.load(folder.resolve("skip-" + i + ".png"));
        }
        var visible = loader.load(last);
        drain();
        assertTrue(skipped.isCancelled());
        assertEquals(last, visible.join().photo().path());
        assertEquals(1, prepared);
        loader.prefetch(first);
        loader.clear();
        drain();
        assertEquals(1, prepared);
    }

    @Test
    void rejectsStalePixelsAndReportsMissingFilesOnlyOnDemand() throws IOException {
        var path = screenshot("next", 16);
        loader.prefetch(path);
        drain();
        screenshot("next", 375);
        var updated = loader.load(path);
        drain();
        assertEquals(375, updated.join().pixels().width());
        loader.prefetch(path);
        drain();
        Files.delete(path);
        var missing = loader.load(path);
        drain();
        assertThrows(CompletionException.class, missing::join);
    }

    @Test
    void checksBudgetBeforeDecodingAndAllowsNormalViewing() throws IOException {
        var path = screenshot("oversized", 30);
        assertNull(Images.readIfFits(path, 8192, 359));
        assertEquals(30, Images.read(path, 8192).getWidth());
    }
}
