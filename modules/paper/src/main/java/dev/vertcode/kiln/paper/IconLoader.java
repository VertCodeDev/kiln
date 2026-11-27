package dev.vertcode.kiln.paper;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.vertcode.kiln.common.IndexEntry;
import dev.vertcode.kiln.common.IndexReader;
import org.jspecify.annotations.NullMarked;

/**
 * Downloads a pack's {@code icons.json}, found through the index with {@link PackFile}, and reads
 * it. Blocking: call it off the server's threads.
 */
@NullMarked
public final class IconLoader {

    /** The message when a pack has no icons file. */
    public static final String NO_ICONS = "pack %s has no icons in the index; publish it again with this Kiln";

    private final IndexReader reader;

    /**
     * @param reader what downloads the file
     */
    public IconLoader(final IndexReader reader) {
        this.reader = reader;
    }

    /**
     * @param file the icons file's entry in the index
     * @return the pack's icons by id
     * @throws IOException when the file cannot be downloaded
     */
    public Map<String, Icon> load(final IndexEntry file) throws IOException {
        return parse(new String(this.reader.download(file.location()), StandardCharsets.UTF_8));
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
