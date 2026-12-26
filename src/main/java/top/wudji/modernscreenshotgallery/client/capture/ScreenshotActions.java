package top.wudji.modernscreenshotgallery.client.capture;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.contents.TranslatableContents;
import top.wudji.modernscreenshotgallery.client.McCompat;
import top.wudji.modernscreenshotgallery.client.PreviewScreen;
import top.wudji.modernscreenshotgallery.client.config.GalleryConfig;
import top.wudji.modernscreenshotgallery.library.CaptureInfo;
import top.wudji.modernscreenshotgallery.library.Photo;
import top.wudji.modernscreenshotgallery.library.PngMetadata;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
//? if >=1.21.11 {
import net.minecraft.resources.Identifier;
import java.util.Optional;
//?}

import static top.wudji.modernscreenshotgallery.ModernScreenshotGallery.LOGGER;
import static top.wudji.modernscreenshotgallery.ModernScreenshotGallery.MOD_ID;
import static top.wudji.modernscreenshotgallery.client.PhotoScreen.label;

public final class ScreenshotActions {
    private static final String ACTION_PREFIX = "/" + MOD_ID + ":action/";

    private record Action(String key, CompletableFuture<Photo> photo) {
    }

    private static final LinkedHashMap<String, Action> ACTIONS = new LinkedHashMap<>();

    private ScreenshotActions() {
    }

    public static void saved(Component message) {
        if (!(message.getContents() instanceof TranslatableContents text)
                || !text.getKey().equals("screenshot.success") || text.getArgs().length == 0
                || !(text.getArgs()[0] instanceof Component name)) {
            return;
        }
        Path rawPath = openFilePath(name.getStyle());
        if (rawPath == null) {
            return;
        }
        if (!GalleryConfig.EMBED.get() && !GalleryConfig.CHAT.get()) {
            return;
        }
        Minecraft client = Minecraft.getInstance();
        Path path = rawPath.toAbsolutePath().normalize();
        Path folder = client.gameDirectory.toPath().toAbsolutePath().normalize().resolve("screenshots");
        if (!folder.equals(path.getParent()) || !path.toString().endsWith(".png")) {
            return;
        }
        CaptureInfo info = GalleryConfig.EMBED.get() ? CaptureContext.collect(client) : CaptureInfo.EMPTY;
        var result = CompletableFuture.supplyAsync(() -> finish(path, info));
        if (!GalleryConfig.CHAT.get()) {
            return;
        }
        var actions = Component.empty();
        for (String key : List.of("preview", "copy", "edit")) {
            String token = UUID.randomUUID().toString();
            ACTIONS.put(token, new Action(key, result));
            if (ACTIONS.size() > 400) {
                var oldest = ACTIONS.entrySet().iterator();
                oldest.next();
                oldest.remove();
            }
            actions.append(Component.literal("[").append(label(key)).append("]").withStyle(style ->
                    style.withColor(ChatFormatting.AQUA).withClickEvent(actionClick(token))));
            actions.append(" ");
        }
        McCompat.addChat(client, actions);
    }

    private static Path openFilePath(Style style) {
        //? if >=1.21.11 {
        if (style.getClickEvent() instanceof ClickEvent.OpenFile file) {
            return file.file().toPath();
        }
        return null;
        //?} else {
        /*ClickEvent click = style.getClickEvent();
        if (click != null && click.getAction() == ClickEvent.Action.OPEN_FILE) {
            return Path.of(click.getValue());
        }
        return null;
        *///?}
    }

    private static ClickEvent actionClick(String token) {
        //? if >=1.21.11 {
        return new ClickEvent.Custom(Identifier.fromNamespaceAndPath(MOD_ID, "screenshot/" + token), Optional.empty());
        //?} else {
        /*return new ClickEvent(ClickEvent.Action.RUN_COMMAND, ACTION_PREFIX + token);
        *///?}
    }

    private static Photo finish(Path path, CaptureInfo info) {
        if (!info.describe().isEmpty()) {
            try {
                long size = Files.size(path);
                Thread.sleep(150);
                if (size == Files.size(path)) {
                    PngMetadata.append(path, info);
                }
            } catch (IOException error) {
                LOGGER.warn("Could not tag screenshot {}", path, error);
            } catch (InterruptedException error) {
                Thread.currentThread().interrupt();
            }
        }
        try {
            return Photo.load(path);
        } catch (IOException error) {
            LOGGER.warn("Screenshot unavailable {}", path, error);
            return null;
        }
    }

    public static boolean handle(Style style) {
        return style != null && handleEvent(style.getClickEvent());
    }

    public static boolean handleEvent(ClickEvent event) {
        String token = extractToken(event);
        if (token == null) {
            return false;
        }
        Action action = ACTIONS.get(token);
        Minecraft client = Minecraft.getInstance();
        if (action == null) {
            McCompat.addChat(client, label("missing"));
            return true;
        }
        var chat = McCompat.currentScreen(client);
        action.photo.thenAcceptAsync(photo -> {
            if (McCompat.currentScreen(client) != chat) {
                return;
            }
            if (photo == null) {
                McCompat.addChat(client, label("missing"));
                return;
            }
            var preview = new PreviewScreen(null, List.of(photo), 0);
            McCompat.setScreen(client, preview);
            switch (action.key) {
                case "copy" -> preview.copyPhoto();
                case "edit" -> preview.editPhoto();
            }
        }, client);
        return true;
    }

    private static String extractToken(ClickEvent event) {
        //? if >=1.21.11 {
        if (event instanceof ClickEvent.Custom custom
                && custom.id().getNamespace().equals(MOD_ID)
                && custom.id().getPath().startsWith("screenshot/")) {
            return custom.id().getPath().substring("screenshot/".length());
        }
        return null;
        //?} else {
        /*if (event != null && event.getAction() == ClickEvent.Action.RUN_COMMAND
                && event.getValue().startsWith(ACTION_PREFIX)) {
            return event.getValue().substring(ACTION_PREFIX.length());
        }
        return null;
        *///?}
    }
}
