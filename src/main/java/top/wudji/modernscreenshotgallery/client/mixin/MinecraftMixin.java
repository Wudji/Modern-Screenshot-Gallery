package top.wudji.modernscreenshotgallery.client.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import top.wudji.modernscreenshotgallery.client.capture.ScreenshotActions;

@Mixin(Minecraft.class)
abstract class MinecraftMixin {
    @Inject(method = "showDebugChat", at = @At("TAIL"))
    private void modern_screenshot_gallery$afterSave(Component message, CallbackInfo callback) {
        ScreenshotActions.saved(message);
    }
}
