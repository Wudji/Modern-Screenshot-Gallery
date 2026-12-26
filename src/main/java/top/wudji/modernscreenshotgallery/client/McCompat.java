package top.wudji.modernscreenshotgallery.client;

import com.mojang.authlib.GameProfile;
import net.minecraft.SharedConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
//? if >=1.21.11 {
import net.minecraft.resources.Identifier;
//?} else {
/*import net.minecraft.resources.ResourceLocation;
*///?}
//? if >=26.4 {
import com.mojang.blaze3d.Blaze3D;
import org.lwjgl.sdl.SDLProperties;
import org.lwjgl.sdl.SDLVideo;
//?} else {
/*import org.lwjgl.glfw.GLFWNativeWin32;
*///?}
//? if >=1.21.11 && <26.4 {
/*import net.minecraft.util.Util;
*///?} else if <1.21.11 {
/*import net.minecraft.Util;
*///?}
import org.lwjgl.system.Platform;

import java.nio.file.Path;

public final class McCompat {
    private McCompat() {
    }

    //? if >=1.21.11 {
    public static Identifier id(String namespace, String path) {
        return Identifier.fromNamespaceAndPath(namespace, path);
    }

    public static Identifier mcId(String path) {
        return Identifier.withDefaultNamespace(path);
    }
    //?} else if >=1.21 {
    /*public static ResourceLocation id(String namespace, String path) {
        return ResourceLocation.fromNamespaceAndPath(namespace, path);
    }

    public static ResourceLocation mcId(String path) {
        return ResourceLocation.withDefaultNamespace(path);
    }
    *///?} else {
    /*public static ResourceLocation id(String namespace, String path) {
        return new ResourceLocation(namespace, path);
    }

    public static ResourceLocation mcId(String path) {
        return new ResourceLocation(path);
    }
    *///?}

    public static Screen currentScreen(Minecraft client) {
        //? if >=26.4 {
        return client.gui.screen();
        //?} else {
        /*return client.screen;
        *///?}
    }

    public static void setScreen(Minecraft client, Screen screen) {
        //? if >=26.4 {
        client.gui.setScreen(screen);
        //?} else {
        /*client.setScreen(screen);
        *///?}
    }

    public static void addChat(Minecraft client, Component message) {
        //? if >=26.4 {
        client.gui.hud.getChat().addClientSystemMessage(message);
        //?} else if >=26.1 {
        /*client.gui.getChat().addClientSystemMessage(message);
        *///?} else {
        /*client.gui.getChat().addMessage(message);
        *///?}
    }

    public static void openPath(Path path) {
        //? if >=26.4 {
        Blaze3D.openPath(path);
        //?} else if >=1.21 {
        /*Util.getPlatform().openPath(path);
        *///?} else {
        /*Util.getPlatform().openFile(path.toFile());
        *///?}
    }

    public static long win32Handle(Minecraft client) {
        if (Platform.get() != Platform.WINDOWS) {
            return 0;
        }
        //? if >=26.4 {
        int properties = SDLVideo.SDL_GetWindowProperties(client.getWindow().handle());
        return SDLProperties.SDL_GetPointerProperty(properties, SDLVideo.SDL_PROP_WINDOW_WIN32_HWND_POINTER, 0);
        //?} else if >=1.21.11 {
        /*return GLFWNativeWin32.glfwGetWin32Window(client.getWindow().handle());
        *///?} else {
        /*return GLFWNativeWin32.glfwGetWin32Window(client.getWindow().getWindow());
        *///?}
    }

    public static boolean hasControlDown(Minecraft client) {
        //? if >=1.21.11 {
        return client.hasControlDown();
        //?} else {
        /*return Screen.hasControlDown();
        *///?}
    }

    public static MutableComponent colored(Component component, int rgb) {
        //? if >=1.21 {
        return component.copy().withColor(rgb);
        //?} else {
        /*return component.copy().withStyle(style -> style.withColor(rgb));
        *///?}
    }

    public static GameProfile gameProfile(Minecraft client) {
        //? if >=1.21 {
        return client.getGameProfile();
        //?} else {
        /*return client.getUser().getGameProfile();
        *///?}
    }

    public static String profileName(Minecraft client) {
        GameProfile profile = gameProfile(client);
        //? if >=1.21.11 {
        return profile.name();
        //?} else {
        /*return profile.getName();
        *///?}
    }

    public static String gameVersion() {
        //? if >=1.21.11 {
        return SharedConstants.getCurrentVersion().name();
        //?} else {
        /*return SharedConstants.getCurrentVersion().getName();
        *///?}
    }

    public static String dimensionPath(ClientLevel level) {
        //? if >=1.21.11 {
        return level.dimension().identifier().getPath();
        //?} else {
        /*return level.dimension().location().getPath();
        *///?}
    }

    public static String biomePath(ClientLevel level, BlockPos pos) {
        //? if >=1.21.11 {
        return level.getBiome(pos).unwrapKey().map(key -> key.identifier().getPath()).orElse("?");
        //?} else {
        /*return level.getBiome(pos).unwrapKey().map(key -> key.location().getPath()).orElse("?");
        *///?}
    }

    public static boolean showsPauseMenu(PauseScreen screen) {
        //? if >=1.21 {
        return screen.showsPauseMenu();
        //?} else {
        /*return !screen.children().isEmpty();
        *///?}
    }

    public static boolean isVisible(AbstractWidget widget) {
        //? if >=26.4 {
        return widget.isVisible();
        //?} else {
        /*return widget.visible;
        *///?}
    }

    public static void setVisible(AbstractWidget widget, boolean visible) {
        //? if >=26.4 {
        widget.setVisible(visible);
        //?} else {
        /*widget.visible = visible;
        *///?}
    }

    public static int widgetRight(AbstractWidget widget) {
        //? if >=1.21 {
        return widget.getRight();
        //?} else {
        /*return widget.getX() + widget.getWidth();
        *///?}
    }

    public static int widgetBottom(AbstractWidget widget) {
        //? if >=1.21 {
        return widget.getBottom();
        //?} else {
        /*return widget.getY() + widget.getHeight();
        *///?}
    }

    public static void clearFocus(Screen screen) {
        //? if >=1.21 {
        screen.clearFocus();
        //?} else {
        /*screen.setFocused(null);
        *///?}
    }

    public static KeyMapping keyMapping(String name, int keyCode) {
        //? if >=1.21.11 {
        return new KeyMapping(name, keyCode, KeyMapping.Category.MISC);
        //?} else {
        /*return new KeyMapping(name, keyCode, "key.categories.misc");
        *///?}
    }
}
