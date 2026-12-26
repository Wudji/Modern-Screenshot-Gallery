package top.wudji.modernscreenshotgallery.client.capture;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.Identifier;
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
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static top.wudji.modernscreenshotgallery.ModernScreenshotGallery.LOGGER;
import static top.wudji.modernscreenshotgallery.ModernScreenshotGallery.MOD_ID;
import static top.wudji.modernscreenshotgallery.client.PhotoScreen.label;

public final class ScreenshotActions {
    private record Action(String key, CompletableFuture<Photo> photo) {
    }

    private static final LinkedHashMap<Identifier, Action> ACTIONS = new LinkedHashMap<>();

    private ScreenshotActions() {
    }

    public static void saved(Component message) {
        if (!(message.getContents() instanceof TranslatableContents text)
                || !text.getKey().equals("screenshot.success") || text.getArgs().length == 0
                || !(text.getArgs()[0] instanceof Component name)
                || !(name.getStyle().getClickEvent() instanceof ClickEvent.OpenFile file)) {
            return;
        }
        if (!GalleryConfig.EMBED.get() && !GalleryConfig.CHAT.get()) {
            return;
        }
        Minecraft client = Minecraft.getInstance();
        Path path = file.file().toPath().toAbsolutePath().normalize();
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
            Identifier id = Identifier.fromNamespaceAndPath(MOD_ID, "screenshot/" + UUID.randomUUID());
            ACTIONS.put(id, new Action(key, result));
            if (ACTIONS.size() > 400) {
                ACTIONS.pollFirstEntry();
            }
            actions.append(Component.literal("[").append(label(key)).append("]").withStyle(style ->
                    style.withColor(ChatFormatting.AQUA).withClickEvent(new ClickEvent.Custom(id, Optional.empty()))));
            actions.append(" ");
        }
        client.gui.hud.getChat().addClientSystemMessage(actions);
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
        if (!(style.getClickEvent() instanceof ClickEvent.Custom click)
                || !click.id().getNamespace().equals(MOD_ID) || !click.id().getPath().startsWith("screenshot/")) {
            return false;
        }
        Action action = ACTIONS.get(click.id());
        Minecraft client = Minecraft.getInstance();
        if (action == null) {
            client.gui.hud.getChat().addClientSystemMessage(label("missing"));
            return true;
        }
        var chat = client.gui.screen();
        action.photo.thenAcceptAsync(photo -> {
            if (client.gui.screen() != chat) {
                return;
            }
            if (photo == null) {
                client.gui.hud.getChat().addClientSystemMessage(label("missing"));
                return;
            }
            var preview = new PreviewScreen(null, List.of(photo), 0, false);
            client.gui.setScreen(preview);
            switch (action.key) {
                case "copy" -> preview.copyPhoto();
                case "edit" -> preview.editPhoto();
            }
        }, client);
        return true;
    }
}
