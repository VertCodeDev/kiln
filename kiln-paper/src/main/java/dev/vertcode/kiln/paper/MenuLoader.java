package dev.vertcode.kiln.paper;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Optional;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.jspecify.annotations.NullMarked;

/**
 * Finds a pack's {@code menus.json} through the index and reads it. Blocking: call it off the
 * server's threads.
 */
@NullMarked
public final class MenuLoader {

    private static final String NO_PACK = "the index has no pack %s";
    private static final String NO_MENUS = "pack %s has no menus in the index; add menus: to its kiln.yml";
    private static final String HTTP_FAILED = "%s answered %d";

    private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).followRedirects(HttpClient.Redirect.NORMAL).build();
    private final Duration timeout;

    /**
     * @param timeout how long to wait for each download
     */
    public MenuLoader(final Duration timeout) {
        this.timeout = timeout;
    }

    /**
     * @param index where the index is: a URL or a file path
     * @param pack the pack's id
     * @return the pack's menus
     * @throws IOException when the index or the menus file cannot be read
     */
    public MenuMarks load(final String index, final String pack) throws IOException {
        URI location = location(index);
        JsonElement root = JsonParser.parseString(new String(this.read(location), StandardCharsets.UTF_8));
        JsonObject packs = root.getAsJsonObject().getAsJsonObject("packs");
        if (packs == null || !packs.has(pack)) {
            throw new IOException(String.format(NO_PACK, pack));
        }

        Optional<JsonObject> menus = Optional.ofNullable(packs.getAsJsonObject(pack).getAsJsonObject("menus"));
        if (menus.isEmpty()) {
            throw new IOException(String.format(NO_MENUS, pack));
        }

        return MenuMarks.parse(this.read(location.resolve(menus.get().get("file").getAsString())));
    }

    private static URI location(final String where) {
        if (where.startsWith("http://") || where.startsWith("https://") || where.startsWith("file:")) {
            return URI.create(where);
        }

        return Path.of(where).toAbsolutePath().toUri();
    }

    private byte[] read(final URI location) throws IOException {
        if ("file".equals(location.getScheme())) {
            return Files.readAllBytes(Path.of(location));
        }

        HttpRequest request = HttpRequest.newBuilder(location).timeout(this.timeout).GET().build();
        try {
            HttpResponse<byte[]> response = this.client.send(request, HttpResponse.BodyHandlers.ofByteArray());
            if (response.statusCode() / 100 != 2) {
                throw new IOException(String.format(HTTP_FAILED, location, response.statusCode()));
            }

            return response.body();
        } catch (final InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IOException("interrupted while reading " + location, exception);
        }
    }
}
