package top.wudji.modernscreenshotgallery.client.editor;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.DefaultPlayerSkin;
//? if >=1.21.11 {
import net.minecraft.resources.Identifier;
//?} else {
/*import net.minecraft.resources.ResourceLocation;
*///?}
import top.wudji.modernscreenshotgallery.client.McCompat;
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
    //? if >=1.21.11 {
    private final CompletableFuture<Identifier> skin;
    private final Identifier fallback;
    //?} else {
    /*private final CompletableFuture<ResourceLocation> skin;
    private final ResourceLocation fallback;
    *///?}

    public Badges(Minecraft client) {
        var profile = McCompat.gameProfile(client);
        //? if >=1.21.11 {
        fallback = DefaultPlayerSkin.get(profile).body().texturePath();
        skin = client.getSkinManager().get(profile)
                .thenApply(result -> result.map(player -> player.body().texturePath()).orElse(fallback));
        //?} else if >=1.21 {
        /*fallback = DefaultPlayerSkin.get(profile).texture();
        skin = client.getSkinManager().getOrLoad(profile)
                .thenApply(player -> player == null ? fallback : player.texture());
        *///?} else {
        /*fallback = DefaultPlayerSkin.getDefaultSkin(profile.getId());
        skin = CompletableFuture.completedFuture(client.getSkinManager().getInsecureSkinLocation(profile));
        *///?}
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
            return resource(McCompat.mcId("textures/" + path + ".png"));
        } catch (IOException error) {
            LOGGER.warn("Missing watermark icon {}", path, error);
            return null;
        }
    }

    //? if >=1.21.11 {
    private static BufferedImage face(Identifier id) {
    //?} else {
    /*private static BufferedImage face(ResourceLocation id) {
    *///?}
        try {
            BufferedImage image;
            if (skinDirectory != null && id.getPath().matches("skins/[a-f0-9]{40}")) {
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

    //? if >=1.21.11 {
    private static BufferedImage resource(Identifier id) throws IOException {
    //?} else {
    /*private static BufferedImage resource(ResourceLocation id) throws IOException {
    *///?}
        try (var stream = Minecraft.getInstance().getResourceManager().open(id)) {
            return ImageIO.read(new MemoryCacheImageInputStream(stream));
        }
    }

    //? if >=1.21.11 {
    CompletableFuture<Identifier> skin() {
    //?} else {
    /*CompletableFuture<ResourceLocation> skin() {
    *///?}
        return skin;
    }
}
