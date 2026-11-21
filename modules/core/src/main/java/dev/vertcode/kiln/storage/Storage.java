package dev.vertcode.kiln.storage;

import java.io.IOException;
import java.util.Optional;

import org.jspecify.annotations.NullMarked;

/**
 * Somewhere packs are published to: a folder, an S3 bucket, anything a {@link StorageProvider}
 * makes. Keys use {@code /} and never start with one ({@code kiln/demo/demo-1.0.4.zip}).
 */
@NullMarked
public interface Storage {

    /**
     * Upload a file, replacing one with the same key.
     *
     * @param key where it goes
     * @param bytes its contents
     * @param contentType its media type, {@code application/zip}
     * @throws IOException when the upload fails
     */
    void put(String key, byte[] bytes, String contentType) throws IOException;

    /**
     * @param key a key
     * @return the file's contents, or empty when there is none
     * @throws IOException when the storage cannot be read
     */
    Optional<byte[]> get(String key) throws IOException;

    /**
     * @return what log lines call this storage, {@code s3 vcd-packs at https://...}
     */
    String describe();
}
