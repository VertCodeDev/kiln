package dev.vertcode.kiln.common;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.jspecify.annotations.NullMarked;

/**
 * Reads the index {@code kiln publish} writes and picks out one kind of file of each pack: its
 * Bedrock pack ({@code bedrock}) or its Geyser item mappings ({@code geyser}). A pack without that
 * entry is skipped.
 */
@NullMarked
public final class IndexReader {

    private static final String BAD_INDEX = "the index at %s is not a Kiln index";
    private static final String HTTP_FAILED = "%s answered %d";

    private final HttpClient client;
    private final Duration timeout;

    /**
     * @param client the HTTP client to download with
     * @param timeout how long to wait for an answer
     */
    public IndexReader(final HttpClient client, final Duration timeout) {
        this.client = client;
        this.timeout = timeout;
    }

    /**
     * @param where a URL or a file path
     * @return the location as a URI, files included, so pack files resolve against it
     */
    public static URI location(final String where) {
        if (where.startsWith("http://") || where.startsWith("https://") || where.startsWith("file:")) {
            return URI.create(where);
        }

        return Path.of(where).toAbsolutePath().toUri();
    }

    /**
     * @param location where the index is
     * @return the index's text
     * @throws IOException when it cannot be read
     */
    public String fetch(final URI location) throws IOException {
        if ("file".equals(location.getScheme())) {
            return Files.readString(Path.of(location), StandardCharsets.UTF_8);
        }

        return new String(this.download(location), StandardCharsets.UTF_8);
    }

    /**
     * @param location a file's address
     * @return its bytes
     * @throws IOException when it cannot be downloaded
     */
    public byte[] download(final URI location) throws IOException {
        if ("file".equals(location.getScheme())) {
            return Files.readAllBytes(Path.of(location));
        }

        // The index is uploaded no-cache; the header also gets past a CDN that ignores that.
        HttpRequest request = HttpRequest.newBuilder(location).timeout(this.timeout).header("Cache-Control", "no-cache").GET().build();
        try {
            HttpResponse<byte[]> response = this.client.send(request, HttpResponse.BodyHandlers.ofByteArray());
            if (response.statusCode() / 100 != 2) {
                throw new IOException(String.format(HTTP_FAILED, location, response.statusCode()));
            }

            return response.body();
        } catch (final InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IOException("interrupted while downloading " + location, exception);
        }
    }

    /**
     * @param location where the index was read from, which files resolve against
     * @param json the index's text
     * @param wanted the pack ids to keep, empty for all
     * @param kind the entry to read, {@code bedrock} or {@code geyser}
     * @param suffix the ending the file gets in the cache
     * @return the files, in the index's order
     */
    public static List<IndexEntry> files(final URI location, final String json, final List<String> wanted, final String kind, final String suffix) {
        JsonElement parsed = JsonParser.parseString(json);
        if (!parsed.isJsonObject() || !parsed.getAsJsonObject().has("packs")) {
            throw new IllegalArgumentException(String.format(BAD_INDEX, location));
        }

        List<IndexEntry> entries = new ArrayList<>();
        JsonObject packs = parsed.getAsJsonObject().getAsJsonObject("packs");
        for (String id : packs.keySet()) {
            if (!wanted.isEmpty() && !wanted.contains(id)) {
                continue;
            }

            JsonObject pack = packs.getAsJsonObject(id);
            if (!pack.has(kind) || !pack.get(kind).isJsonObject()) {
                continue;
            }

            JsonObject entry = pack.getAsJsonObject(kind);
            String version = pack.has("version") ? pack.get("version").getAsString() : "?";
            URI file = location.resolve(entry.get("file").getAsString());
            entries.add(new IndexEntry(id, version, file, entry.get("sha1").getAsString().toLowerCase(Locale.ROOT), suffix));
        }

        return entries;
    }
}
