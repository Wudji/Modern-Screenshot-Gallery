package top.wudji.modernscreenshotgallery.client;

import net.minecraft.client.Minecraft;
import top.wudji.modernscreenshotgallery.client.PhotoTexture.Pixels;
import top.wudji.modernscreenshotgallery.client.config.GalleryConfig;
import top.wudji.modernscreenshotgallery.library.Images;
import top.wudji.modernscreenshotgallery.library.Photo;

import java.io.IOException;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

import static top.wudji.modernscreenshotgallery.ModernScreenshotGallery.LOGGER;

final class Thumbnails implements AutoCloseable {
    private final LinkedHashMap<Photo, PhotoTexture> textures = new LinkedHashMap<>(80, 0.75f, true);
    private final Map<Photo, Pixels> ready = new LinkedHashMap<>();
    private final Set<Photo> pending = new HashSet<>();
    private final Set<Photo> failed = new HashSet<>();
    private volatile boolean closed;

    void beginFrame() {
        int limit = GalleryConfig.LIMIT.get();
        while (textures.size() > limit - Math.min(ready.size(), 3)) {
            var oldest = textures.entrySet().iterator();
            oldest.next().getValue().close();
            oldest.remove();
        }
        var iterator = ready.entrySet().iterator();
        for (int i = 0; i < 3 && iterator.hasNext(); i++) {
            var entry = iterator.next();
            textures.put(entry.getKey(), new PhotoTexture(entry.getValue()));
            iterator.remove();
        }
    }

    PhotoTexture get(Photo photo) {
        PhotoTexture result = textures.get(photo);
        if (result == null && !failed.contains(photo) && !ready.containsKey(photo)
                && pending.size() + ready.size() < 4 && pending.add(photo)) {
            PhotoScreen.WORKERS.execute(() -> load(photo));
        }
        return result;
    }

    boolean failed(Photo photo) {
        return failed.contains(photo);
    }

    private void load(Photo photo) {
        try {
            if (closed) {
                return;
            }
            Pixels image = Pixels.prepare(Images.read(photo.path(), 360));
            Minecraft.getInstance().execute(() -> {
                pending.remove(photo);
                if (!closed) {
                    ready.put(photo, image);
                }
            });
        } catch (IOException | RuntimeException error) {
            if (closed) {
                return;
            }
            LOGGER.warn("Cannot decode {}", photo.path(), error);
            Minecraft.getInstance().execute(() -> {
                pending.remove(photo);
                failed.add(photo);
            });
        }
    }

    @Override
    public void close() {
        closed = true;
        textures.values().forEach(PhotoTexture::close);
        textures.clear();
        ready.clear();
    }
}
