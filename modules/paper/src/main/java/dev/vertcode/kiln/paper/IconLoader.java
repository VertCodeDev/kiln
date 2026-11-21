package dev.vertcode.kiln.paper;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.vertcode.kiln.common.IndexReader;
import org.jspecify.annotations.NullMarked;

/**
 * Finds a pack's {@code icons.json} through the index and reads it. Blocking: call it off the
 * server's threads.
 */
@NullMarked
public final class IconLoader {

    private static final String NO_PACK = "the index has no pack %s";
    private static final String NO_ICONS = "pack %s has no icons in the index; publish it again with this Kiln";

    private final IndexReader reader;

    /**
     * @param timeout how long to wait for each download
     */
    public IconLoader(final Duration timeout) {
        HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).followRedirects(HttpClient.Redirect.NORMAL).build();
        this.reader = new IndexReader(client, timeout);
    }

    /**
     * @param index where the index is: a URL or a file path
     * @param pack the pack's id
     * @return the pack's icons by id
     * @throws IOException when the index or the icons file cannot be read
     */
    public Map<String, Icon> load(final String index, final String pack) throws IOException {
        URI location = IndexReader.location(index);
        JsonObject packs = JsonParser.parseString(this.reader.fetch(location)).getAsJsonObject().getAsJsonObject("packs");
        if (packs == null || !packs.has(pack)) {
            throw new IOException(String.format(NO_PACK, pack));
        }

        JsonObject entry = packs.getAsJsonObject(pack).getAsJsonObject("icons");
        if (entry == null) {
            throw new IOException(String.format(NO_ICONS, pack));
        }

        byte[] bytes = this.reader.download(location.resolve(entry.get("file").getAsString()));
        return parse(new String(bytes, StandardCharsets.UTF_8));
    }

    /**
     * @param json an {@code icons.json}
     * @return its icons by id
     */
    static Map<String, Icon> parse(final String json) {
        Map<String, Icon> icons = new LinkedHashMap<>();
        JsonObject listed = JsonParser.parseString(json).getAsJsonObject().getAsJsonObject("icons");
        if (listed == null) {
            return icons;
        }

        for (Map.Entry<String, JsonElement> element : listed.entrySet()) {
            JsonObject icon = element.getValue().getAsJsonObject();
            boolean bedrock = icon.has("bedrock") && icon.get("bedrock").getAsBoolean();
            icons.put(element.getKey(), new Icon(element.getKey(), icon.get("glyph").getAsString(), bedrock));
        }

        return icons;
    }
}
