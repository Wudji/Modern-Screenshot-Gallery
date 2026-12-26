package top.wudji.modernscreenshotgallery.client.mixin;

//? if >=1.21.11 {
import net.minecraft.client.renderer.texture.SkinTextureDownloader;
import net.minecraft.client.resources.SkinManager;
import net.minecraft.server.Services;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import top.wudji.modernscreenshotgallery.client.editor.Badges;

import java.nio.file.Path;
import java.util.concurrent.Executor;

@Mixin(SkinManager.class)
abstract class SkinManagerMixin {
    @Inject(method = "<init>", at = @At("RETURN"))
    private void modern_screenshot_gallery$skins(Path directory, Services services, SkinTextureDownloader downloader,
                                                 Executor executor, CallbackInfo callback) {
        Badges.setSkinDirectory(directory);
    }
}
//?} else if >=1.21 {
/*import com.mojang.authlib.minecraft.MinecraftSessionService;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.client.resources.SkinManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import top.wudji.modernscreenshotgallery.client.editor.Badges;

import java.nio.file.Path;
import java.util.concurrent.Executor;

@Mixin(SkinManager.class)
abstract class SkinManagerMixin {
    @Inject(method = "<init>", at = @At("RETURN"))
    private void modern_screenshot_gallery$skins(TextureManager textureManager, Path directory,
                                                 MinecraftSessionService service, Executor executor, CallbackInfo callback) {
        Badges.setSkinDirectory(directory);
    }
}
*///?} else {
/*import com.mojang.authlib.minecraft.MinecraftSessionService;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.client.resources.SkinManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import top.wudji.modernscreenshotgallery.client.editor.Badges;

import java.io.File;

@Mixin(SkinManager.class)
abstract class SkinManagerMixin {
    @Inject(method = "<init>", at = @At("RETURN"))
    private void modern_screenshot_gallery$skins(TextureManager textureManager, File directory,
                                                 MinecraftSessionService service, CallbackInfo callback) {
        Badges.setSkinDirectory(directory.toPath());
    }
}
*///?}
