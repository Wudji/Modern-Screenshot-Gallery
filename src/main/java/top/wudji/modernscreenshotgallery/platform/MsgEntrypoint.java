package top.wudji.modernscreenshotgallery.platform;

import top.wudji.modernscreenshotgallery.ModernScreenshotGallery;
import top.wudji.modernscreenshotgallery.client.GalleryAccess;
import top.wudji.modernscreenshotgallery.client.config.GalleryConfig;
//? if fabric {
import fuzs.forgeconfigapiport.fabric.api.v6.ConfigRegistry;
import fuzs.forgeconfigapiport.fabric.fml.config.ModConfig;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.fabricmc.api.ClientModInitializer;

public class MsgEntrypoint implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        ConfigRegistry.INSTANCE.register(ModernScreenshotGallery.MOD_ID, ModConfig.Type.CLIENT, GalleryConfig.SPEC);
        KeyMappingHelper.registerKeyMapping(GalleryAccess.OPEN);
        ClientTickEvents.END_CLIENT_TICK.register(GalleryAccess::tick);
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) ->
                GalleryAccess.attach(screen, button -> Screens.getWidgets(screen).add(button)));
        ModernScreenshotGallery.initClient();
    }
}
//?} else if neoforge {
/*import fuzs.forgeconfigapiport.neoforge.api.v6.ForgeConfigRegistry;
import net.neoforged.fml.ModContainer;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import top.wudji.modernscreenshotgallery.client.config.ConfigScreen;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.Mod;
import net.minecraft.client.Minecraft;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;

@Mod(value = ModernScreenshotGallery.MOD_ID, dist = Dist.CLIENT)
public class MsgEntrypoint {
    public MsgEntrypoint(IEventBus bus, ModContainer container) {
        container.registerExtensionPoint(IConfigScreenFactory.class, (mod, parent) -> new ConfigScreen(parent));
        ForgeConfigRegistry.INSTANCE.register(container, ModConfig.Type.CLIENT, GalleryConfig.SPEC);
        bus.addListener((RegisterKeyMappingsEvent event) -> event.register(GalleryAccess.OPEN));
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post event) -> GalleryAccess.tick(Minecraft.getInstance()));
        NeoForge.EVENT_BUS.addListener((ScreenEvent.Init.Post event) ->
                GalleryAccess.attach(event.getScreen(), event::addListener));
        ModernScreenshotGallery.initClient();
    }
}
*///?}
