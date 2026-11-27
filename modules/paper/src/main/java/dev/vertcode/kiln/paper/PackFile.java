package dev.vertcode.kiln.paper;

import java.io.IOException;
import java.net.URI;
import java.util.List;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.vertcode.kiln.common.IndexEntry;
import dev.vertcode.kiln.common.IndexReader;
import org.jspecify.annotations.NullMarked;

/**
 * Finds one of a pack's extra files, its {@code menus} or {@code icons}, in the index text the
 * plugin already read, so a reload downloads the index once and not once per file. The entry's
 * SHA-1 tells whether the file changed since the last read.
 */
@NullMarked
public final class PackFile {

    /** The menus file, for Bedrock menu titles. */
    public static final String MENUS = "menus";
    /** The icons file, for the placeholders. */
    public static final String ICONS = "icons";

    private static final String NO_PACK = "the index has no pack %s";

    private PackFile() {
    }

    /**
     * @param location where the index was read from, which files resolve against
     * @param json the index's text
     * @param pack the pack's id
     * @param kind {@link #MENUS} or {@link #ICONS}
     * @param missing the message when the pack has no such file, with {@code %s} for the pack
     * @return the file's entry: where it is and its SHA-1
     * @throws IOException when the index has no such pack or the pack no such file
     */
    public static IndexEntry find(final URI location, final String json, final String pack, final String kind, final String missing) throws IOException {
        List<IndexEntry> files;
        try {
            files = IndexReader.files(location, json, List.of(pack), kind, "." + kind + ".json");
        } catch (final RuntimeException exception) {
            throw new IOException("the " + kind + " entry of " + pack + " cannot be read: " + exception.getMessage(), exception);
        }

        if (!files.isEmpty()) {
            return files.get(0);
        }

        JsonElement root = JsonParser.parseString(json);
        JsonObject packs = root.isJsonObject() ? root.getAsJsonObject().getAsJsonObject("packs") : null;
        if (packs == null || !packs.has(pack)) {
            throw new IOException(String.format(NO_PACK, pack));
        }

        throw new IOException(String.format(missing, pack));
    }
}
