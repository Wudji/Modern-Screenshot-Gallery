package top.wudji.modernscreenshotgallery.client.config;

import net.minecraftforge.common.ForgeConfigSpec;

public final class GalleryConfig {
    private static final ForgeConfigSpec.Builder BUILDER = new ForgeConfigSpec.Builder();
    public static final ForgeConfigSpec.BooleanValue TITLE = BUILDER.define("showTitleScreenButton", true);
    public static final ForgeConfigSpec.BooleanValue PAUSE = BUILDER.define("showPauseScreenButton", true);
    public static final ForgeConfigSpec.IntValue COLUMNS = BUILDER.defineInRange("galleryColumns", 4, 2, 8);
    public static final ForgeConfigSpec.IntValue LIMIT = BUILDER.defineInRange("maxGpuThumbnailTextures", 80, 32, 256);
    public static final ForgeConfigSpec.BooleanValue CHAT = BUILDER.define("enhanceF2ChatMessage", true);
    public static final ForgeConfigSpec.BooleanValue EMBED = BUILDER.define("embedGameMetadataInPng", false);
    public static final ForgeConfigSpec.BooleanValue GRAPHICS = BUILDER.define("metadataIncludeShaderAndFov", true);
    public static final ForgeConfigSpec.BooleanValue BIOME = BUILDER.define("metadataIncludeBiome", true);
    public static final ForgeConfigSpec.BooleanValue WORLD = BUILDER.define("metadataIncludeWorldName", false);
    public static final ForgeConfigSpec.BooleanValue COORDS = BUILDER.define("metadataIncludeCoordinates", false);
    public static final ForgeConfigSpec SPEC = BUILDER.build();

    private GalleryConfig() {
    }

    public static <T> void set(ForgeConfigSpec.ConfigValue<T> setting, T value) {
        setting.set(value);
        SPEC.save();
    }
}
