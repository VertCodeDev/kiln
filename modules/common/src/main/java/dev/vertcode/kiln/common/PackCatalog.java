package dev.vertcode.kiln.common;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.stream.Collectors;

import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/**
 * Holds the index a server plugin sends packs from and reads it again on demand. The index is
 * swapped in with one volatile write, so a thread looking a pack up never sees half a reload, and
 * a read that fails for any reason leaves the last good index in place.
 *
 * <p>Every good read is also kept on disk. A server that starts while the storage cannot be
 * reached sends packs from that copy until a reload gets through.
 */
@NullMarked
public final class PackCatalog {

    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(10L);

    private static final String LOADED = "Pack index read from %s: %s";
    private static final String LOADED_NOTHING = "Pack index read from %s: it lists no Java packs, nobody is offered one";
    private static final String UNREADABLE = "Pack index at %s could not be read (%s), keeping the last good index";
    private static final String REJECTED = "Pack index from %s was rejected (%s), keeping the last good index";
    private static final String CACHE_FAILED = "Pack index copy %s could not be written: %s";
    private static final String PACK_SUMMARY = "%s %s (%s)";

    private final Path cacheFile;
    private final KilnLog log;
    private final HttpClient client = HttpClient.newBuilder()
        .connectTimeout(CONNECT_TIMEOUT)
        .followRedirects(HttpClient.Redirect.NORMAL)
        .build();

    private volatile PackIndex index = PackIndex.EMPTY;
    private volatile @Nullable Instant readAt;

    /**
     * @param cacheFile where the last good index is kept between starts
     * @param log the plugin's logger
     */
    public PackCatalog(final Path cacheFile, final KilnLog log) {
        this.cacheFile = cacheFile;
        this.log = log;
    }

    /**
     * Serve from the copy the last good read left on disk, when there is one. Reads a small local
     * file, so it is safe while the server is still starting.
     *
     * @param location the index URL the copy's files resolve against
     */
    public void loadCache(final URI location) {
        if (Files.notExists(this.cacheFile)) {
            return;
        }

        try {
            String json = Files.readString(this.cacheFile, StandardCharsets.UTF_8);
            this.publish(PackIndex.parse(location, json), Files.getLastModifiedTime(this.cacheFile).toInstant(), this.cacheFile.toString());
        } catch (final IOException | IllegalArgumentException exception) {
            this.log.warn(String.format(REJECTED, this.cacheFile, exception.getMessage()));
        }
    }

    /**
     * Read the index and publish it. Waits on the network for up to {@code timeout}: call it from
     * a thread that may block, never from an event handler.
     *
     * @param location where the index is, a URL or a file
     * @param timeout how long the request may take
     * @return whether a new index was published; on {@code false} the last good one stays
     */
    public boolean refresh(final URI location, final Duration timeout) {
        String json;
        try {
            json = new IndexReader(this.client, timeout).fetch(location);
        } catch (final IOException exception) {
            this.log.warn(String.format(UNREADABLE, location, exception.getMessage()));
            return false;
        }

        PackIndex parsed;
        try {
            parsed = PackIndex.parse(location, json);
        } catch (final IllegalArgumentException exception) {
            this.log.warn(String.format(REJECTED, location, exception.getMessage()));
            return false;
        }

        this.publish(parsed, Instant.now(), location.toString());
        this.writeCache(json);
        return true;
    }

    /**
     * Drop the HTTP client's threads and connections. The catalog is not used afterwards.
     */
    public void close() {
        this.client.shutdownNow();
    }

    /**
     * @return the index being served, {@link PackIndex#EMPTY} before the first good read
     */
    public PackIndex index() {
        return this.index;
    }

    /**
     * @return when the served index was read, or {@code null} before the first good read
     */
    public @Nullable Instant readAt() {
        return this.readAt;
    }

    private void publish(final PackIndex parsed, final Instant at, final String source) {
        this.index = parsed;
        this.readAt = at;
        if (parsed.isEmpty()) {
            this.log.warn(String.format(LOADED_NOTHING, source));
            return;
        }

        String summary = parsed.packs().stream()
            .map(pack -> String.format(PACK_SUMMARY, pack.id(), pack.version(), pack.shortHash()))
            .collect(Collectors.joining(", "));
        this.log.info(String.format(LOADED, source, summary));
    }

    private void writeCache(final String json) {
        try {
            Files.createDirectories(this.cacheFile.getParent());
            Files.writeString(this.cacheFile, json, StandardCharsets.UTF_8);
        } catch (final IOException exception) {
            this.log.warn(String.format(CACHE_FAILED, this.cacheFile, exception.getMessage()));
        }
    }
}
