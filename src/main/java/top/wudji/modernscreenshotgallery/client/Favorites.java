package top.wudji.modernscreenshotgallery.client;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import com.google.gson.reflect.TypeToken;
import net.minecraft.client.Minecraft;
import top.wudji.modernscreenshotgallery.library.Photo;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static top.wudji.modernscreenshotgallery.ModernScreenshotGallery.LOGGER;

final class Favorites {
    private static final Gson GSON = new Gson();
    private static final Path FILE = Minecraft.getInstance().gameDirectory.toPath()
            .resolve("screenshots/.msg_favorites.json");
    private static final Set<String> NAMES = load();

    private Favorites() {
    }

    private static Set<String> load() {
        if (Files.exists(FILE)) {
            try {
                var names = GSON.fromJson(Files.readString(FILE), new TypeToken<Set<String>>() {});
                if (names != null) {
                    return names;
                }
            } catch (IOException | JsonParseException error) {
                LOGGER.warn("Could not read favorites", error);
            }
        }
        return new HashSet<>();
    }

    static Set<String> snapshot() {
        return Set.copyOf(NAMES);
    }

    static boolean contains(String name) {
        return NAMES.contains(name);
    }

    static void toggle(String name) {
        if (!NAMES.remove(name)) {
            NAMES.add(name);
        }
        save();
    }

    static void remove(List<Photo> photos) {
        if (NAMES.removeAll(photos.stream().map(Photo::name).toList())) {
            save();
        }
    }

    static void replaced(String name, String replacement) {
        if (NAMES.remove(name)) {
            if (replacement != null) {
                NAMES.add(replacement);
            }
            save();
        }
    }

    private static void save() {
        try {
            Files.writeString(FILE, GSON.toJson(NAMES));
        } catch (IOException error) {
            LOGGER.error("Cannot save favorites", error);
        }
    }
}
