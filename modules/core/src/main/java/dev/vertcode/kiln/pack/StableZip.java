package dev.vertcode.kiln.pack;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.Map;
import java.util.TreeMap;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import org.jspecify.annotations.NullMarked;

/**
 * Writes zips that are the same, byte for byte, every time they are built from the same files:
 * entries sorted, one fixed time on every entry. So the same pack always has the same SHA-1, and a
 * client that already has it does not download it again.
 */
@NullMarked
public final class StableZip {

    private static final LocalDateTime FIXED_TIME = LocalDateTime.of(2000, 1, 1, 0, 0);

    private StableZip() {
    }

    /**
     * @param files the zip's files by path
     * @return the zip's bytes
     * @throws IOException when a file cannot be written
     */
    public static byte[] write(final Map<String, byte[]> files) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(bytes)) {
            zip.setLevel(9);
            for (Map.Entry<String, byte[]> file : new TreeMap<>(files).entrySet()) {
                ZipEntry entry = new ZipEntry(file.getKey());
                entry.setTimeLocal(FIXED_TIME);
                zip.putNextEntry(entry);
                zip.write(file.getValue());
                zip.closeEntry();
            }
        }

        return bytes.toByteArray();
    }

    /**
     * @param bytes any bytes
     * @return their SHA-1 as 40 lower case hex characters
     */
    public static String sha1(final byte[] bytes) {
        return digest("SHA-1", bytes);
    }

    /**
     * @param bytes any bytes
     * @return their SHA-256 as 64 lower case hex characters
     */
    public static String sha256(final byte[] bytes) {
        return digest("SHA-256", bytes);
    }

    private static String digest(final String algorithm, final byte[] bytes) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance(algorithm).digest(bytes));
        } catch (final NoSuchAlgorithmException exception) {
            throw new IllegalStateException(algorithm + " is missing from this Java", exception);
        }
    }
}
