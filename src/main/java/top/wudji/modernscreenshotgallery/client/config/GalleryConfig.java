package top.wudji.modernscreenshotgallery.client.config;

import net.minecraftforge.common.ForgeConfigSpec;
import top.wudji.modernscreenshotgallery.edit.Palette;
import top.wudji.modernscreenshotgallery.edit.Watermark;

public final class GalleryConfig {
    private static final ForgeConfigSpec.Builder BUILDER = new ForgeConfigSpec.Builder();
    public static final ForgeConfigSpec.BooleanValue TITLE = BUILDER.define("showTitleScreenButton", true);
    public static final ForgeConfigSpec.BooleanValue PAUSE = BUILDER.define("showPauseScreenButton", true);
    public static final ForgeConfigSpec.IntValue COLUMNS = BUILDER.defineInRange("galleryColumns", 4, 2, 8);
    public static final ForgeConfigSpec.IntValue LIMIT = BUILDER.defineInRange("maxGpuThumbnailTextures", 80, 32, 256);
    public static final ForgeConfigSpec.BooleanValue CHAT = BUILDER.define("enhanceF2ChatMessage", true);
    public static final ForgeConfigSpec.BooleanValue EMBED = BUILDER.define("embedGameMetadataInPng", false);
    public static final ForgeConfigSpec.BooleanValue GRAPHICS = BUILDER.define("metadataIncludeShaderAndFov", false);
    public static final ForgeConfigSpec.BooleanValue BIOME = BUILDER.define("metadataIncludeBiome", false);
    public static final ForgeConfigSpec.BooleanValue WORLD = BUILDER.define("metadataIncludeWorldName", false);
    public static final ForgeConfigSpec.BooleanValue COORDS = BUILDER.define("metadataIncludeCoordinates", false);
    public static final ForgeConfigSpec.EnumValue<Watermark.Template> TEMPLATE =
            BUILDER.defineEnum("defaultWatermarkTemplate", Watermark.Template.FLAGSHIP_BAR);
    public static final ForgeConfigSpec.EnumValue<Palette.Mode> PALETTE =
            BUILDER.defineEnum("defaultWatermarkPaletteMode", Palette.Mode.AMBIENT_LIGHT);
    public static final ForgeConfigSpec.EnumValue<Watermark.Badge> BADGE =
            BUILDER.defineEnum("defaultWatermarkBadge", Watermark.Badge.PLAYER_HEAD);
    public static final ForgeConfigSpec.ConfigValue<String> SIGNATURE = BUILDER.define("defaultSignature", "");
    public static final ForgeConfigSpec.ConfigValue<String> HEADING = BUILDER.define("defaultHeading", "");
    public static final ForgeConfigSpec.ConfigValue<String> CAPTION = BUILDER.define("defaultCaption", "");
    public static final ForgeConfigSpec.EnumValue<CaptionSource> TITLE_SOURCE =
            BUILDER.defineEnum("headingSource", CaptionSource.PLAYER);
    public static final ForgeConfigSpec.EnumValue<CaptionSource> SIGNATURE_SOURCE =
            BUILDER.defineEnum("signatureSource", CaptionSource.AUTO_WORLD);
    public static final ForgeConfigSpec.EnumValue<CaptionSource> CAPTION_SOURCE =
            BUILDER.defineEnum("captionSource", CaptionSource.TIME);
    public static final ForgeConfigSpec SPEC = BUILDER.build();

    private GalleryConfig() {
    }

    public static <T> void set(ForgeConfigSpec.ConfigValue<T> setting, T value) {
        setting.set(value);
        SPEC.save();
    }
}
