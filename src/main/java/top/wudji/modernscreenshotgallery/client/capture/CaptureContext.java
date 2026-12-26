package top.wudji.modernscreenshotgallery.client.capture;

import net.minecraft.SharedConstants;
import net.minecraft.client.Minecraft;
import top.wudji.modernscreenshotgallery.client.config.GalleryConfig;
import top.wudji.modernscreenshotgallery.library.CaptureInfo;

import static top.wudji.modernscreenshotgallery.ModernScreenshotGallery.LOGGER;

final class CaptureContext {
    private CaptureContext() {
    }

    static CaptureInfo collect(Minecraft client) {
        String graphics = null;
        String biome = null;
        String world = null;
        String coordinates = null;
        if (GalleryConfig.GRAPHICS.get()) {
            graphics = SharedConstants.getCurrentVersion().name() + " · FOV " + client.options.fov().get()
                    + " · " + client.options.renderDistance().get() + " chunks" + shader();
        }
        if (client.level != null && client.player != null) {
            var pos = client.player.blockPosition();
            if (GalleryConfig.BIOME.get()) {
                biome = client.level.dimension().identifier().getPath() + " · " + client.level.getBiome(pos)
                        .unwrapKey().map(key -> key.identifier().getPath()).orElse("?");
            }
            if (GalleryConfig.COORDS.get()) {
                coordinates = pos.toShortString();
            }
            if (GalleryConfig.WORLD.get()) {
                if (client.getSingleplayerServer() != null) {
                    world = client.getSingleplayerServer().getWorldData().getLevelName();
                } else if (client.getCurrentServer() != null) {
                    world = client.getCurrentServer().name;
                }
            }
        }
        return new CaptureInfo(graphics, biome, world, coordinates);
    }

    private static String shader() {
        for (String name : new String[]{"net.irisshaders.iris.Iris", "net.coderbot.iris.Iris"}) {
            try {
                var iris = Class.forName(name, false, CaptureContext.class.getClassLoader());
                Object pack = iris.getMethod("getCurrentPackName").invoke(null);
                return pack instanceof String value && !value.isBlank() ? " · " + value : "";
            } catch (ClassNotFoundException absent) {
                // Try the legacy Iris/Oculus namespace.
            } catch (ReflectiveOperationException | LinkageError error) {
                LOGGER.debug("Shader pack name unavailable", error);
            }
        }
        return "";
    }
}
