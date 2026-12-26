package top.wudji.modernscreenshotgallery.client.editor;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.resources.Identifier;
import top.wudji.modernscreenshotgallery.edit.Watermark.Badge;

import javax.imageio.ImageIO;
import javax.imageio.stream.MemoryCacheImageInputStream;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Path;
import java.util.EnumMap;
import java.util.concurrent.CompletableFuture;

import static top.wudji.modernscreenshotgallery.ModernScreenshotGallery.LOGGER;

public final class Badges {
    private static Path skinDirectory;
    private final EnumMap<Badge, BufferedImage> icons = new EnumMap<>(Badge.class);
    private final CompletableFuture<Identifier> skin;
    private final Identifier fallback;

    public Badges(Minecraft client) {
        var profile = client.getGameProfile();
        fallback = DefaultPlayerSkin.get(profile).body().texturePath();
        skin = client.getSkinManager().get(profile)
                .thenApply(result -> result.map(player -> player.body().texturePath()).orElse(fallback));
    }

    public static void setSkinDirectory(Path path) {
        skinDirectory = path;
    }

    synchronized BufferedImage get(Badge badge) {
        if (badge == Badge.NONE) {
            return null;
        }
        if (badge == Badge.PLAYER_HEAD) {
            if (!skin.isDone()) {
                return face(fallback);
            }
            return icons.computeIfAbsent(badge, key -> face(skin.exceptionally(error -> fallback).join()));
        }
        return icons.computeIfAbsent(badge, this::load);
    }

    private BufferedImage load(Badge badge) {
        String path = switch (badge) {
            case GRASS -> "block/grass_block_side";
            case REDSTONE -> "block/redstone_block";
            case EMERALD -> "item/emerald";
            case APPLE -> "item/apple";
            case PLAYER_HEAD, NONE -> throw new IllegalArgumentException("Not an item badge: " + badge);
        };
        try {
            return resource(Identifier.withDefaultNamespace("textures/" + path + ".png"));
        } catch (IOException error) {
            LOGGER.warn("Missing watermark icon {}", path, error);
            return null;
        }
    }

    private static BufferedImage face(Identifier id) {
        try {
            BufferedImage image;
            if (id.getPath().matches("skins/[a-f0-9]{40}")) {
                String hash = id.getPath().substring(6);
                image = ImageIO.read(skinDirectory.resolve(hash.substring(0, 2)).resolve(hash).toFile());
            } else {
                image = resource(id);
            }
            if (image == null || image.getWidth() < 64 || image.getHeight() < 16) {
                return null;
            }
            var icon = new BufferedImage(8, 8, BufferedImage.TYPE_INT_ARGB);
            var g = icon.createGraphics();
            g.drawImage(image.getSubimage(8, 8, 8, 8), 0, 0, null);
            g.drawImage(image.getSubimage(40, 8, 8, 8), 0, 0, null);
            g.dispose();
            return icon;
        } catch (IOException error) {
            LOGGER.warn("Cannot read player skin {}", id, error);
            return null;
        }
    }

    private static BufferedImage resource(Identifier id) throws IOException {
        try (var stream = Minecraft.getInstance().getResourceManager().open(id)) {
            return ImageIO.read(new MemoryCacheImageInputStream(stream));
        }
    }

    CompletableFuture<Identifier> skin() {
        return skin;
    }
}
