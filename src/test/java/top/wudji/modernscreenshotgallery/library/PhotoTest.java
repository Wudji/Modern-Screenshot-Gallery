package top.wudji.modernscreenshotgallery.library;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class PhotoTest {
    @TempDir Path folder;

    @Test
    void preservesPixelsAndNeverOverwrites() throws IOException {
        Path path = folder.resolve("2026-12-26_14.30.12.png");
        var image = new BufferedImage(800, 450, BufferedImage.TYPE_INT_RGB);
        image.setRGB(8, 9, 0xff781234);
        ImageIO.write(image, "png", path.toFile());
        var info = new CaptureInfo("26.4.1", "森林", null, null);
        PngMetadata.append(path, info);
        assertEquals(info, PngMetadata.read(path));
        assertThrows(IOException.class, () -> PngMetadata.append(path, info));
        assertEquals(image.getRGB(8, 9), ImageIO.read(path.toFile()).getRGB(8, 9));
        Photo photo = Photo.scan(folder).getFirst();
        assertEquals(14, photo.taken().getHour());
        assertEquals(360, Images.read(photo.path(), 360).getWidth());
        assertEquals(203, Images.read(photo.path(), 360).getHeight());
        try (var files = Files.list(folder)) {
            assertEquals(1, files.count());
        }
        assertEquals(CaptureInfo.EMPTY, PngMetadata.read(Images.saveCopy(photo, image)));
        Images.saveCopy(photo, image);
        Path export = Files.createDirectory(folder.resolve("export"));
        Images.export(photo, export);
        assertEquals(CaptureInfo.EMPTY, PngMetadata.read(export.resolve(photo.name())));
        assertEquals(info, Photo.load(path).info());
        assertEquals(3, Photo.scan(folder).size());
        assertThrows(IOException.class, () -> photo.rename("../other"));
        assertThrows(IOException.class, () -> photo.rename(photo.stem() + "_edited"));
        Files.writeString(path, "bad file");
        assertThrows(IOException.class, () -> PngMetadata.append(path, info));
        assertEquals("bad file", Files.readString(path));
    }

    @Test
    void directoryIndexDoesNotReadImageContents() throws IOException {
        var image = new BufferedImage(2, 2, BufferedImage.TYPE_INT_RGB);
        var path = folder.resolve("tagged.png");
        ImageIO.write(image, "png", path.toFile());
        var info = new CaptureInfo(null, "forest", null, null);
        PngMetadata.append(path, info);
        for (int i = 0; i < 1000; i++) {
            Files.createFile(folder.resolve(i + ".png"));
        }
        var photos = Photo.scan(folder);
        assertEquals(1001, photos.size());
        assertEquals(0, photos.stream().filter(photo -> photo.info() != CaptureInfo.EMPTY).count());
        assertEquals(info, Photo.load(path).info());
    }
}
