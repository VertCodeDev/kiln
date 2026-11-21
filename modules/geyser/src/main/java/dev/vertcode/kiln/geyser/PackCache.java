package dev.vertcode.kiln.geyser;

import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.FileTime;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;

import org.jspecify.annotations.NullMarked;

/**
 * Keeps every downloaded file (Bedrock packs, item mappings) in the extension's {@code cache/}
 * folder, named by its SHA-1. A pack already there is not downloaded again, and when the storage cannot be reached the
 * newest copy of each pack is used, so Geyser still starts with the pack it had.
 */
@NullMarked
public final class PackCache {

    private static final int KEEP = 3;

    private final Path folder;

    /**
     * @param folder the cache folder
     */
    public PackCache(final Path folder) {
        this.folder = folder;
    }

    /**
     * @param entry a pack
     * @return the cached file of exactly this build, if it is there and whole
     * @throws IOException when the cache cannot be read
     */
    public Optional<Path> exact(final IndexEntry entry) throws IOException {
        Path file = this.folder.resolve(entry.cacheName());
        if (Files.isRegularFile(file) && sha1(Files.readAllBytes(file)).equals(entry.sha1())) {
            return Optional.of(file);
        }

        return Optional.empty();
    }

    /**
     * Store a downloaded pack, after checking it is the file the index promised.
     *
     * @param entry the pack
     * @param bytes what was downloaded
     * @return the cached file
     * @throws IOException when the bytes do not match or cannot be written
     */
    public Path store(final IndexEntry entry, final byte[] bytes) throws IOException {
        String actual = sha1(bytes);
        if (!actual.equals(entry.sha1())) {
            throw new IOException("the download of " + entry.id() + " has SHA-1 " + actual + ", the index says " + entry.sha1());
        }

        Files.createDirectories(this.folder);
        Path file = this.folder.resolve(entry.cacheName());
        Path temporary = this.folder.resolve(entry.cacheName() + ".part");
        Files.write(temporary, bytes);
        Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        Files.setLastModifiedTime(file, FileTime.fromMillis(System.currentTimeMillis()));
        this.prune(entry.id(), entry.suffix());
        return file;
    }

    /**
     * @param id a pack's id
     * @param suffix the kind of file, {@code .mcpack} or {@code .geyser.json}
     * @return the newest cached file of that pack, for when the storage cannot be reached
     * @throws IOException when the cache cannot be read
     */
    public Optional<Path> newest(final String id, final String suffix) throws IOException {
        List<Path> files = this.files(id, suffix);
        Path newest = null;
        for (Path file : files) {
            if (newest == null || Files.getLastModifiedTime(file).compareTo(Files.getLastModifiedTime(newest)) > 0) {
                newest = file;
            }
        }

        return Optional.ofNullable(newest);
    }

    private void prune(final String id, final String suffix) throws IOException {
        List<Path> files = this.files(id, suffix);
        files.sort((left, right) -> {
            try {
                return Files.getLastModifiedTime(right).compareTo(Files.getLastModifiedTime(left));
            } catch (final IOException exception) {
                return 0;
            }
        });

        for (int i = KEEP; i < files.size(); i++) {
            Files.deleteIfExists(files.get(i));
        }
    }

    private List<Path> files(final String id, final String suffix) throws IOException {
        List<Path> files = new ArrayList<>();
        if (!Files.isDirectory(this.folder)) {
            return files;
        }

        try (DirectoryStream<Path> stream = Files.newDirectoryStream(this.folder, id + "-*" + suffix)) {
            for (Path file : stream) {
                String name = file.getFileName().toString();
                // A pack id can contain -, so only count names that are exactly <id>-<40 hex><suffix>.
                if (name.length() == id.length() + 1 + 40 + suffix.length()) {
                    files.add(file);
                }
            }
        }

        return files;
    }

    /**
     * @param bytes any bytes
     * @return their SHA-1, lower case hex
     */
    public static String sha1(final byte[] bytes) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-1").digest(bytes));
        } catch (final NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-1 is missing from this Java", exception);
        }
    }
}
