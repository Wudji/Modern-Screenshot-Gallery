package top.wudji.modernscreenshotgallery.client.mixin;

//? if >=26.4 {
import net.minecraft.client.Minecraft;
//?} else {
/*import net.minecraft.client.gui.components.ChatComponent;
*///?}
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import top.wudji.modernscreenshotgallery.client.capture.ScreenshotActions;

//? if >=26.4 {
@Mixin(Minecraft.class)
abstract class MinecraftMixin {
    @Inject(method = "showDebugChat", at = @At("TAIL"))
    private void modern_screenshot_gallery$afterSave(Component message, CallbackInfo callback) {
        ScreenshotActions.saved(message);
    }
}
//?} else if >=26.1 {
/*@Mixin(ChatComponent.class)
abstract class MinecraftMixin {
    @Inject(method = "addClientSystemMessage", at = @At("TAIL"))
    private void modern_screenshot_gallery$afterSave(Component message, CallbackInfo callback) {
        ScreenshotActions.saved(message);
    }
}
*///?} else {
/*@Mixin(ChatComponent.class)
abstract class MinecraftMixin {
    @Inject(method = "addMessage(Lnet/minecraft/network/chat/Component;)V", at = @At("TAIL"))
    private void modern_screenshot_gallery$afterSave(Component message, CallbackInfo callback) {
        ScreenshotActions.saved(message);
    }
}
*///?}
