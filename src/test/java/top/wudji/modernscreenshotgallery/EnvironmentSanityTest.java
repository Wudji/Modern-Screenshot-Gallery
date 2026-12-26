package top.wudji.modernscreenshotgallery;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class EnvironmentSanityTest {
    @Test
    void modIdMatchesExpectedValue() {
        assertEquals("modern_screenshot_gallery", ModernScreenshotGallery.MOD_ID);
    }
}
