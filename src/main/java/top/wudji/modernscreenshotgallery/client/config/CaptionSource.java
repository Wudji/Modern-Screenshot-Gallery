package top.wudji.modernscreenshotgallery.client.config;

import net.minecraft.client.Minecraft;
import top.wudji.modernscreenshotgallery.client.McCompat;
import top.wudji.modernscreenshotgallery.edit.Watermark;
import top.wudji.modernscreenshotgallery.edit.Watermark.Slot;
import top.wudji.modernscreenshotgallery.library.Photo;

import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;

public enum CaptionSource {
    PLAYER, AUTO_WORLD, CAPTURED_WORLD, CURRENT_WORLD, TIME, CUSTOM, HIDDEN,
    CAPTURED_GRAPHICS, CAPTURED_BIOME, CAPTURED_COORDS;

    public static List<CaptionSource> captured(Photo photo) {
        return Stream.of(CAPTURED_WORLD, CAPTURED_GRAPHICS, CAPTURED_BIOME, CAPTURED_COORDS)
                .filter(choice -> !choice.resolve(photo, "").isBlank())
                .toList();
    }

    public String resolve(Photo photo, String custom) {
        return switch (this) {
            case PLAYER -> McCompat.profileName(Minecraft.getInstance());
            case AUTO_WORLD -> photo.info().worldOr(CURRENT_WORLD.resolve(photo, ""));
            case CAPTURED_WORLD -> Objects.toString(photo.info().world(), "");
            case CAPTURED_GRAPHICS -> Objects.toString(photo.info().graphics(), "");
            case CAPTURED_BIOME -> Objects.toString(photo.info().biome(), "");
            case CAPTURED_COORDS -> Objects.toString(photo.info().coordinates(), "");
            case CURRENT_WORLD -> {
                Minecraft client = Minecraft.getInstance();
                if (client.getSingleplayerServer() != null) {
                    yield client.getSingleplayerServer().getWorldData().getLevelName();
                }
                yield client.getCurrentServer() == null ? "" : client.getCurrentServer().name;
            }
            case TIME -> Watermark.time(photo);
            case CUSTOM -> custom;
            case HIDDEN -> "";
        };
    }

    public static CaptionSource configured(Slot slot) {
        return switch (slot) {
            case HEADING -> GalleryConfig.TITLE_SOURCE.get();
            case SIGNATURE -> {
                var saved = GalleryConfig.SIGNATURE_SOURCE.get();
                // Earlier builds used CUSTOM with an empty string as the default.
                yield saved == CUSTOM && GalleryConfig.SIGNATURE.get().isBlank() ? AUTO_WORLD : saved;
            }
            case CAPTION -> GalleryConfig.CAPTION_SOURCE.get();
        };
    }

    public static String custom(Slot slot) {
        return switch (slot) {
            case HEADING -> GalleryConfig.HEADING.get();
            case SIGNATURE -> GalleryConfig.SIGNATURE.get();
            case CAPTION -> GalleryConfig.CAPTION.get();
        };
    }

    public static String defaultText(Slot slot, Photo photo) {
        return configured(slot).resolve(photo, custom(slot));
    }

    public void save(Slot slot, String custom) {
        var source = switch (slot) {
            case HEADING -> GalleryConfig.TITLE_SOURCE;
            case SIGNATURE -> GalleryConfig.SIGNATURE_SOURCE;
            case CAPTION -> GalleryConfig.CAPTION_SOURCE;
        };
        source.set(this);
        if (this == CUSTOM) {
            switch (slot) {
                case HEADING -> GalleryConfig.HEADING.set(custom);
                case SIGNATURE -> GalleryConfig.SIGNATURE.set(custom);
                case CAPTION -> GalleryConfig.CAPTION.set(custom);
            }
        }
        GalleryConfig.SPEC.save();
    }
}
