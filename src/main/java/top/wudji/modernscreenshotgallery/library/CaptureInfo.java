package top.wudji.modernscreenshotgallery.library;

import java.util.stream.Collectors;
import java.util.stream.Stream;

public record CaptureInfo(String graphics, String biome, String world, String coordinates) {
    public static final CaptureInfo EMPTY = new CaptureInfo(null, null, null, null);

    public String worldOr(String currentWorld) {
        return world == null || world.isBlank() ? currentWorld : world;
    }

    public String describe() {
        return Stream.of(graphics, biome, world, coordinates)
                .filter(value -> value != null && !value.isBlank())
                .collect(Collectors.joining(" · "));
    }
}
