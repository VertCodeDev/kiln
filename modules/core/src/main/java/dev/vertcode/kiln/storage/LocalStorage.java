package dev.vertcode.kiln.storage;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Optional;

import org.jspecify.annotations.NullMarked;

/**
 * Files in a folder, one file per key. A file is written next to its place and moved in, so a
 * server reading the folder never sees half a pack.
 */
@NullMarked
public final class LocalStorage implements Storage {

    private final Path folder;

    /**
     * @param folder the folder keys are relative to
     */
    public LocalStorage(final Path folder) {
        this.folder = folder;
    }

    @Override
    public void put(final String key, final byte[] bytes, final String contentType) throws IOException {
        Path file = this.file(key);
        Files.createDirectories(file.getParent());
        Path temporary = file.resolveSibling(file.getFileName() + ".part");
        Files.write(temporary, bytes);
        Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
    }

    @Override
    public Optional<byte[]> get(final String key) throws IOException {
        Path file = this.file(key);
        return Files.isRegularFile(file) ? Optional.of(Files.readAllBytes(file)) : Optional.empty();
    }

    @Override
    public String describe() {
        return "local " + this.folder;
    }

    private Path file(final String key) {
        Path file = this.folder.resolve(key).normalize();
        if (!file.startsWith(this.folder)) {
            throw new IllegalArgumentException("key " + key + " leaves the storage folder");
        }

        return file;
    }
}
