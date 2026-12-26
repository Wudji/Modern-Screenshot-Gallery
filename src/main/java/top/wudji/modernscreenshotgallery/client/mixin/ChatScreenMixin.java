package top.wudji.modernscreenshotgallery.client.mixin;

import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.network.chat.Style;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import top.wudji.modernscreenshotgallery.client.capture.ScreenshotActions;

@Mixin(ChatScreen.class)
abstract class ChatScreenMixin {
    @Inject(method = "handleComponentClicked", at = @At("HEAD"), cancellable = true)
    private void modern_screenshot_gallery$click(Style clicked, boolean insert, CallbackInfoReturnable<Boolean> result) {
        if (!insert && ScreenshotActions.handle(clicked)) {
            result.setReturnValue(true);
        }
    }
}
