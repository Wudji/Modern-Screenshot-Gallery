package top.wudji.modernscreenshotgallery.client.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import net.minecraft.client.Minecraft;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.HashSet;
import java.util.Set;

import static top.wudji.modernscreenshotgallery.ModernScreenshotGallery.LOGGER;
import static top.wudji.modernscreenshotgallery.ModernScreenshotGallery.MOD_ID;

public final class GalleryConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static GalleryConfig current;

    boolean showTitleScreenButton = true;
    boolean showPauseScreenButton = true;
    int maxGpuThumbnailTextures = 80;
    private int galleryColumns = 4;
    private Set<String> favorites = new HashSet<>();

    private static Path file() {
        return Minecraft.getInstance().gameDirectory.toPath().resolve("config").resolve(MOD_ID + ".json");
    }

    public static GalleryConfig get() {
        if (current == null) {
            current = load();
        }
        return current;
    }

    private static GalleryConfig load() {
        if (Files.exists(file())) {
            try {
                GalleryConfig config = GSON.fromJson(Files.readString(file()), GalleryConfig.class);
                if (config != null && config.favorites != null) {
                    config.galleryColumns = Math.clamp(config.galleryColumns, 2, 8);
                    config.maxGpuThumbnailTextures = Math.clamp(config.maxGpuThumbnailTextures, 32, 256);
                    return config;
                }
            } catch (IOException | JsonParseException error) {
                LOGGER.warn("Cannot load gallery configuration", error);
            }
        }
        return new GalleryConfig();
    }

    public void save() {
        try {
            Path temp = Files.createTempFile(Files.createDirectories(file().getParent()), ".gallery", ".tmp");
            Files.writeString(temp, GSON.toJson(this));
            Files.move(temp, file(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException error) {
            LOGGER.error("Cannot save gallery configuration", error);
        }
    }

    public int columns() {
        return galleryColumns;
    }

    public void columns(int columns) {
        galleryColumns = Math.clamp(columns, 2, 8);
        save();
    }

    public boolean showButton(boolean title) {
        return title ? showTitleScreenButton : showPauseScreenButton;
    }

    public int textureLimit() {
        return maxGpuThumbnailTextures;
    }

    public boolean favorite(String name) {
        return favorites.contains(name);
    }

    public void toggle(String name) {
        if (!favorites.remove(name)) {
            favorites.add(name);
        }
        save();
    }

    public void replaced(String name, String replacement) {
        if (favorites.remove(name)) {
            if (replacement != null) {
                favorites.add(replacement);
            }
            save();
        }
    }
}
