package top.wudji.modernscreenshotgallery.library;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.Arrays;
import java.util.zip.CRC32;

import static java.nio.charset.StandardCharsets.UTF_8;

public final class PngMetadata {
    private static final long SIGNATURE = 0x89504e470d0a1a0aL;
    private static final int TEXT = 0x69545874;
    private static final byte[] PREFIX = "ModernScreenshotGallery\0\0\0\0\0".getBytes(UTF_8);
    private static final Gson GSON = new Gson();

    private PngMetadata() {
    }

    public static CaptureInfo read(Path file) throws IOException {
        try (var input = FileChannel.open(file, StandardOpenOption.READ, LinkOption.NOFOLLOW_LINKS)) {
            return scan(input);
        }
    }

    // Seek past pixel data, even for panoramas. A null result means incomplete or invalid PNG.
    private static CaptureInfo scan(FileChannel input) throws IOException {
        long size = input.size();
        ByteBuffer header = ByteBuffer.allocate(8);
        if (input.read(header) != 8 || header.flip().getLong() != SIGNATURE) {
            return null;
        }
        for (long offset = 8; offset <= size - 12;) {
            input.position(offset);
            if (input.read(header.clear()) != 8) {
                return null;
            }
            int length = header.flip().getInt();
            int type = header.getInt();
            offset += 12L + length;
            if (length < 0 || offset > size) {
                return null;
            }
            if (type == 0x49454e44) {
                return length == 0 && offset == size && input.read(header.clear()) == 4
                        && header.flip().getInt() == 0xae426082 ? CaptureInfo.EMPTY : null;
            }
            if (type == TEXT && length > PREFIX.length && length <= 16384) {
                ByteBuffer data = ByteBuffer.allocate(length + 4);
                if (input.read(data) == data.capacity() && Arrays.equals(data.array(), 0, PREFIX.length,
                        PREFIX, 0, PREFIX.length)) {
                    return decode(data, length);
                }
            }
        }
        return null;
    }

    private static CaptureInfo decode(ByteBuffer data, int length) {
        CRC32 crc = new CRC32();
        crc.update("iTXt".getBytes(UTF_8));
        crc.update(data.array(), 0, length);
        if ((int) crc.getValue() != data.getInt(length)) {
            return null;
        }
        try {
            String json = new String(data.array(), PREFIX.length, length - PREFIX.length, UTF_8);
            return GSON.fromJson(json, CaptureInfo.class);
        } catch (JsonParseException invalid) {
            return null;
        }
    }

    public static void append(Path file, CaptureInfo info) throws IOException {
        byte[] json = GSON.toJson(info).getBytes(UTF_8);
        int length = PREFIX.length + json.length;
        ByteBuffer chunk = ByteBuffer.allocate(length + 12);
        chunk.putInt(length).putInt(TEXT).put(PREFIX).put(json);
        CRC32 crc = new CRC32();
        crc.update(chunk.array(), 4, length + 4);
        chunk.putInt((int) crc.getValue()).flip();

        Path temp = Files.createTempFile(file.getParent(), ".capture-", ".tmp");
        try {
            var modified = Files.getLastModifiedTime(file);
            long size = Files.size(file);
            try (var input = FileChannel.open(file, StandardOpenOption.READ, LinkOption.NOFOLLOW_LINKS);
                 var lock = input.tryLock(0, Long.MAX_VALUE, true);
                 var output = FileChannel.open(temp, StandardOpenOption.WRITE)) {
                if (lock == null || scan(input) != CaptureInfo.EMPTY || input.size() != size) {
                    throw new IOException("PNG incomplete, locked or already tagged");
                }
                copy(input, output, 0, size - 12);
                while (chunk.hasRemaining()) {
                    output.write(chunk);
                }
                copy(input, output, size - 12, 12);
            }
            if (size != Files.size(file) || !modified.equals(Files.getLastModifiedTime(file))) {
                throw new IOException("Screenshot changed during metadata write");
            }
            Files.setLastModifiedTime(temp, modified);
            Files.move(temp, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(temp);
        }
    }

    private static void copy(FileChannel input, FileChannel output, long offset, long count) throws IOException {
        while (count > 0) {
            long copied = input.transferTo(offset, count, output);
            if (copied == 0) {
                throw new IOException("Screenshot truncated during metadata write");
            }
            offset += copied;
            count -= copied;
        }
    }
}
