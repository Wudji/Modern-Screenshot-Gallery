package top.wudji.modernscreenshotgallery.platform;

import top.wudji.modernscreenshotgallery.ModernScreenshotGallery;
import top.wudji.modernscreenshotgallery.client.GalleryAccess;
import top.wudji.modernscreenshotgallery.client.config.GalleryConfig;
//? if fabric {
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
//? if >=26.4 {
import fuzs.forgeconfigapiport.fabric.api.v6.ConfigRegistry;
import fuzs.forgeconfigapiport.fabric.fml.config.ModConfig;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
//?} else if >=26.1 {
/*import fuzs.forgeconfigapiport.fabric.api.v5.ConfigRegistry;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.neoforged.fml.config.ModConfig;
*///?} else if >=1.21.11 {
/*import fuzs.forgeconfigapiport.fabric.api.v5.ConfigRegistry;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.neoforged.fml.config.ModConfig;
*///?} else if >=1.21 {
/*import fuzs.forgeconfigapiport.fabric.api.forge.v4.ForgeConfigRegistry;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.neoforged.fml.config.ModConfig;
*///?} else {
/*import fuzs.forgeconfigapiport.api.config.v2.ForgeConfigRegistry;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraftforge.fml.config.ModConfig;
*///?}

public class MsgEntrypoint implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        //? if >=26.1 {
        ConfigRegistry.INSTANCE.register(ModernScreenshotGallery.MOD_ID, ModConfig.Type.CLIENT, GalleryConfig.SPEC);
        KeyMappingHelper.registerKeyMapping(GalleryAccess.OPEN);
        ClientTickEvents.END_CLIENT_TICK.register(GalleryAccess::tick);
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) ->
                GalleryAccess.attach(screen, button -> Screens.getWidgets(screen).add(button)));
        //?} else if >=1.21.11 {
        /*ConfigRegistry.INSTANCE.register(ModernScreenshotGallery.MOD_ID, ModConfig.Type.CLIENT, GalleryConfig.SPEC);
        KeyBindingHelper.registerKeyBinding(GalleryAccess.OPEN);
        ClientTickEvents.END_CLIENT_TICK.register(GalleryAccess::tick);
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) ->
                GalleryAccess.attach(screen, button -> Screens.getButtons(screen).add(button)));
        *///?} else {
        /*ForgeConfigRegistry.INSTANCE.register(ModernScreenshotGallery.MOD_ID, ModConfig.Type.CLIENT, GalleryConfig.SPEC);
        KeyBindingHelper.registerKeyBinding(GalleryAccess.OPEN);
        ClientTickEvents.END_CLIENT_TICK.register(GalleryAccess::tick);
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) ->
                GalleryAccess.attach(screen, button -> Screens.getButtons(screen).add(button)));
        *///?}
        ModernScreenshotGallery.initClient();
    }
}
//?} else if neoforge {
/*//? if >=26.4 {
import fuzs.forgeconfigapiport.neoforge.api.v6.ForgeConfigRegistry;
//?} else if >=1.21.11 {
/^import fuzs.forgeconfigapiport.neoforge.api.v5.ForgeConfigRegistry;
^///?} else {
/^import fuzs.forgeconfigapiport.neoforge.api.forge.v4.ForgeConfigRegistry;
^///?}
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.common.NeoForge;
import top.wudji.modernscreenshotgallery.client.config.ConfigScreen;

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
*///?} else if forge {
/*import net.minecraft.client.Minecraft;
import net.minecraftforge.client.ConfigScreenHandler;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLEnvironment;
import top.wudji.modernscreenshotgallery.client.config.ConfigScreen;

@Mod(ModernScreenshotGallery.MOD_ID)
public class MsgEntrypoint {
    public MsgEntrypoint() {
        if (!FMLEnvironment.dist.isClient()) {
            return;
        }
        ModLoadingContext.get().registerConfig(ModConfig.Type.CLIENT, GalleryConfig.SPEC);
        ModLoadingContext.get().registerExtensionPoint(ConfigScreenHandler.ConfigScreenFactory.class,
                () -> new ConfigScreenHandler.ConfigScreenFactory((mc, parent) -> new ConfigScreen(parent)));
        FMLJavaModLoadingContext.get().getModEventBus()
                .addListener((RegisterKeyMappingsEvent event) -> event.register(GalleryAccess.OPEN));
        MinecraftForge.EVENT_BUS.addListener((TickEvent.ClientTickEvent event) -> {
            if (event.phase == TickEvent.Phase.END) {
                GalleryAccess.tick(Minecraft.getInstance());
            }
        });
        MinecraftForge.EVENT_BUS.addListener((ScreenEvent.Init.Post event) ->
                GalleryAccess.attach(event.getScreen(), event::addListener));
        ModernScreenshotGallery.initClient();
    }
}
*///?}
