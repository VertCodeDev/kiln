package dev.vertcode.kiln.publish;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.jspecify.annotations.NullMarked;

/**
 * The index every proxy and Geyser reads to find which pack a server wears and where its files are.
 * One index can hold the packs of several projects; a publish replaces only its own entries.
 * <pre>
 * {
 *   "schema": 2,
 *   "packs": {
 *     "demo": {
 *       "servers": ["demo*"],
 *       "version": "1.0.14",
 *       "java":    { "file": "demo/demo-1.0.14-a1b2c3d.zip", "sha1": "..." },
 *       "bedrock": { "file": "demo/demo-1.0.14-a1b2c3d.mcpack", "sha1": "...", "uuid": "..." },
 *       "geyser":  { "file": "demo/demo-1.0.14-a1b2c3d.geyser.json", "sha1": "..." },
 *       "menus":   { "file": "demo/demo-1.0.14-a1b2c3d.menus.json", "sha1": "..." },
 *       "icons":   { "file": "demo/demo-1.0.14-a1b2c3d.icons.json", "sha1": "..." }
 *     }
 *   }
 * }
 * </pre>
 * Every {@code file} is relative to the index itself, so the index never names the host it is
 * served from.
 */
@NullMarked
public final class PackIndex {

    /** The index format Kiln writes. */
    public static final int SCHEMA = 2;

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    private final JsonObject root;

    private PackIndex(final JsonObject root) {
        this.root = root;
    }

    /**
     * @param existing the index as it is in the storage, or empty when there is none yet
     * @return the index to change; an index of schema 1 keeps its packs and is written as schema 2
     */
    public static PackIndex read(final Optional<byte[]> existing) {
        JsonObject root = new JsonObject();
        if (existing.isPresent()) {
            JsonElement parsed = JsonParser.parseString(new String(existing.get(), StandardCharsets.UTF_8));
            if (parsed.isJsonObject()) {
                root = parsed.getAsJsonObject();
            }
        }

        if (!root.has("packs") || !root.get("packs").isJsonObject()) {
            root.add("packs", new JsonObject());
        }

        JsonObject packs = root.getAsJsonObject("packs");
        for (String id : List.copyOf(packs.keySet())) {
            JsonObject pack = packs.getAsJsonObject(id);
            if (pack.has("file") && !pack.has("java")) {
                JsonObject java = new JsonObject();
                java.add("file", pack.remove("file"));
                java.add("sha1", pack.remove("sha1"));
                pack.add("java", java);
            }
        }

        root.addProperty("schema", SCHEMA);
        return new PackIndex(root);
    }

    /**
     * Set one pack's entry, replacing what the index had for it.
     *
     * @param id the pack's id
     * @param servers the servers that wear it
     * @param version its version
     * @param java its Java file and SHA-1
     * @param bedrock its Bedrock file, SHA-1 and id, when it has one
     * @param mappings its Geyser item mappings, when it has custom items
     * @param menus its {@code menus.json}, when it has menus
     */
    public void put(
        final String id,
        final List<String> servers,
        final String version,
        final IndexFile java,
        final Optional<IndexFile> bedrock,
        final Optional<IndexFile> mappings,
        final Optional<IndexFile> menus
    ) {
        JsonObject pack = new JsonObject();
        JsonArray list = new JsonArray();
        servers.forEach(list::add);
        pack.add("servers", list);
        pack.addProperty("version", version);
        pack.add("java", java.json());
        bedrock.ifPresent(file -> pack.add("bedrock", file.json()));
        mappings.ifPresent(file -> pack.add("geyser", file.json()));
        menus.ifPresent(file -> pack.add("menus", file.json()));
        this.root.getAsJsonObject("packs").add(id, pack);
    }

    /**
     * Add a pack's {@code icons.json}, the glyph names Kiln's Paper plugin offers as
     * {@code %kiln_icon_<id>%}, to a pack {@link #put} already wrote.
     *
     * @param id the pack's id
     * @param icons its {@code icons.json}
     */
    public void putIcons(final String id, final IndexFile icons) {
        JsonObject pack = this.root.getAsJsonObject("packs").getAsJsonObject(id);
        if (pack != null) {
            pack.add("icons", icons.json());
        }
    }

    /**
     * @return the index as the bytes to upload
     */
    public byte[] bytes() {
        return (GSON.toJson(this.root) + "\n").getBytes(StandardCharsets.UTF_8);
    }

    /**
     * @return the ids of every pack the index holds
     */
    public List<String> ids() {
        return List.copyOf(this.root.getAsJsonObject("packs").keySet());
    }
}
