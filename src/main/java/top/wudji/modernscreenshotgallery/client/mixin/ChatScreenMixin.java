package top.wudji.modernscreenshotgallery.client.mixin;

//? if >=26.4 {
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
//?} else if >=1.21.11 {
/*import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.ClickEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import top.wudji.modernscreenshotgallery.client.capture.ScreenshotActions;

@Mixin(Screen.class)
abstract class ChatScreenMixin {
    @Inject(method = "defaultHandleClickEvent", at = @At("HEAD"), cancellable = true)
    private static void modern_screenshot_gallery$click(ClickEvent event, Minecraft client, Screen screen, CallbackInfo callback) {
        if (ScreenshotActions.handleEvent(event)) {
            callback.cancel();
        }
    }
}
*///?} else {
/*import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Style;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import top.wudji.modernscreenshotgallery.client.capture.ScreenshotActions;

@Mixin(Screen.class)
abstract class ChatScreenMixin {
    @Inject(method = "handleComponentClicked", at = @At("HEAD"), cancellable = true)
    private void modern_screenshot_gallery$click(Style clicked, CallbackInfoReturnable<Boolean> result) {
        if (ScreenshotActions.handle(clicked)) {
            result.setReturnValue(true);
        }
    }
}
*///?}
