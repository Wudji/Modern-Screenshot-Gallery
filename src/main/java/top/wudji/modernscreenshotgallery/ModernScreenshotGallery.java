package top.wudji.modernscreenshotgallery;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class ModernScreenshotGallery {
    public static final String MOD_ID = "modern_screenshot_gallery";
    public static final String MOD_NAME = "Modern Screenshot Gallery";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_NAME);

    private ModernScreenshotGallery() {
    }

    public static void initClient() {
        LOGGER.info("{} initialized.", MOD_NAME);
    }
}
