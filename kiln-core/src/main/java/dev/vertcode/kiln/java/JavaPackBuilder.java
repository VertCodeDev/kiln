package dev.vertcode.kiln.java;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.jspecify.annotations.NullMarked;

import dev.vertcode.kiln.check.Issue;
import dev.vertcode.kiln.config.JavaSettings;
import dev.vertcode.kiln.config.PackSettings;
import dev.vertcode.kiln.pack.PackTree;
import dev.vertcode.kiln.pack.PackVersion;

/**
 * Lays out the Java pack's files: the merged sources plus a {@code pack.mcmeta}. A source's own
 * {@code pack.mcmeta} is kept with {@code {{VERSION}}} filled in; without one, Kiln writes it from
 * {@code java:} and {@code pack:} in {@code kiln.yml}.
 */
@NullMarked
public final class JavaPackBuilder {

    /** The pack's metadata file. */
    public static final String MCMETA = "pack.mcmeta";

    /** What a source's {@code pack.mcmeta} writes where the version goes. */
    public static final String VERSION_TOKEN = "{{VERSION}}";

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    private JavaPackBuilder() {
    }

    /**
     * @param tree the merged sources
     * @param pack the pack's settings
     * @param java the Java settings
     * @param version the build's version
     * @param issues where to note a missing format
     * @return the Java pack's files by path
     */
    public static Map<String, byte[]> files(final PackTree tree, final PackSettings pack, final JavaSettings java, final PackVersion version, final List<Issue> issues) {
        Map<String, byte[]> files = new TreeMap<>(tree.files());
        Optional<byte[]> own = tree.file(MCMETA);
        String meta;
        if (own.isPresent()) {
            meta = new String(own.get(), StandardCharsets.UTF_8).replace(VERSION_TOKEN, version.text());
        } else if (java.packFormat().isPresent()) {
            meta = GSON.toJson(generated(pack, java, version)) + "\n";
        } else {
            issues.add(Issue.error(MCMETA, "no source has a pack.mcmeta and java.pack-format is not set in kiln.yml"));
            meta = "{}";
        }

        files.put(MCMETA, meta.getBytes(StandardCharsets.UTF_8));
        return files;
    }

    /**
     * @param files the Java pack's files
     * @return the top folders the {@code pack.mcmeta} names as overlays, which a compat build
     *     leaves out
     */
    public static List<String> overlayFolders(final Map<String, byte[]> files) {
        List<String> folders = new ArrayList<>();
        byte[] meta = files.get(MCMETA);
        if (meta == null) {
            return folders;
        }

        try {
            JsonObject root = JsonParser.parseString(new String(meta, StandardCharsets.UTF_8)).getAsJsonObject();
            if (!root.has("overlays")) {
                return folders;
            }

            JsonArray entries = root.getAsJsonObject("overlays").getAsJsonArray("entries");
            for (JsonElement entry : entries) {
                folders.add(entry.getAsJsonObject().get("directory").getAsString());
            }
        } catch (final RuntimeException exception) {
            return folders;
        }

        return folders;
    }

    /**
     * @param files the Java pack's files
     * @return the same files with the overlays and their list taken out of {@code pack.mcmeta}
     */
    public static Map<String, byte[]> withoutOverlays(final Map<String, byte[]> files) {
        List<String> overlays = overlayFolders(files);
        Map<String, byte[]> kept = new TreeMap<>();
        for (Map.Entry<String, byte[]> entry : files.entrySet()) {
            String top = entry.getKey().contains("/") ? entry.getKey().substring(0, entry.getKey().indexOf('/')) : "";
            if (!overlays.contains(top)) {
                kept.put(entry.getKey(), entry.getValue());
            }
        }

        byte[] meta = kept.get(MCMETA);
        if (meta != null) {
            JsonObject root = JsonParser.parseString(new String(meta, StandardCharsets.UTF_8)).getAsJsonObject();
            root.remove("overlays");
            kept.put(MCMETA, (GSON.toJson(root) + "\n").getBytes(StandardCharsets.UTF_8));
        }

        return kept;
    }

    private static JsonObject generated(final PackSettings pack, final JavaSettings java, final PackVersion version) {
        JsonObject inner = new JsonObject();
        int format = java.packFormat().orElse(0);
        inner.addProperty("pack_format", format);
        if (java.minFormat() != format || java.maxFormat() != format) {
            JsonArray supported = new JsonArray();
            supported.add(java.minFormat());
            supported.add(java.maxFormat());
            inner.add("supported_formats", supported);
            inner.addProperty("min_format", java.minFormat());
            inner.addProperty("max_format", java.maxFormat());
        }

        String description = pack.description().isEmpty() ? pack.name() : pack.description();
        inner.addProperty("description", description.replace(VERSION_TOKEN, version.text()));
        JsonObject root = new JsonObject();
        root.add("pack", inner);
        return root;
    }
}
