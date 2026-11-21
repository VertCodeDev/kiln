package dev.vertcode.kiln.common;

import java.net.URI;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import org.jspecify.annotations.NullMarked;

/**
 * One read of the index {@code kiln publish} writes, seen from the Java side: every pack's Java zip
 * and the servers that wear it. Immutable, so a reload swaps the whole index and a reader never
 * sees half of one.
 *
 * <p>A pack's {@code java.file} resolves against the index's own URL, so the index never names the
 * host it is served from. Server names compare without case. A name ending in {@code *} covers
 * every server that starts with it, the longest prefix winning, and {@code *} alone covers every
 * server no other pack names. A pack called {@code <id>-compat} is the compat build of pack
 * {@code <id>}: the same pack without overlays, for clients that cannot load the full one. Schema 1
 * indexes, with {@code file} and {@code sha1} on the pack itself, are read too.
 */
@NullMarked
public final class PackIndex {

    /**
     * What is served before the first read: no packs, so nobody is offered one.
     */
    public static final PackIndex EMPTY = new PackIndex(Map.of(), Map.of(), List.of());

    private static final List<String> SCHEMAS = List.of("1", "2");
    private static final String WILDCARD = "*";
    private static final String COMPAT_SUFFIX = "-compat";
    private static final Pattern SHA1 = Pattern.compile("[0-9a-f]{40}");
    private static final Pattern SERVER = Pattern.compile("\\*|[a-z0-9_.-]+\\*?");

    private static final String NOT_AN_OBJECT = "the index is not a JSON object";
    private static final String UNKNOWN_SCHEMA = "schema %s is not one Kiln reads (%s)";
    private static final String NO_PACKS = "the index has no packs object";
    private static final String MISSING = "pack %s has no %s";
    private static final String BAD_SHA1 = "pack %s has a sha1 that is not 40 hex characters";
    private static final String BAD_SERVER = "pack %s lists %s, which is not a server name";
    private static final String BAD_URL = "pack %s resolves to %s, which is not an http(s) URL";
    private static final String LISTED_TWICE = "server %s is listed under both %s and %s";

    private final Map<String, JavaPack> packs;
    private final Map<String, JavaPack> byName;
    // Longest prefix first, so survival-event-* wins over survival-* and the bare * comes last.
    private final List<Map.Entry<String, JavaPack>> byPrefix;

    private PackIndex(final Map<String, JavaPack> packs, final Map<String, JavaPack> byName, final List<Map.Entry<String, JavaPack>> byPrefix) {
        this.packs = packs;
        this.byName = byName;
        this.byPrefix = byPrefix;
    }

    /**
     * Parse the index. One bad pack rejects the whole read: the caller keeps its last good index,
     * which is safer than serving part of a new one. A pack without a Java zip, such as a
     * Bedrock-only one, is left out.
     *
     * @param location the URL the index was read from, which every file resolves against
     * @param json the index's text
     * @return the parsed index
     * @throws IllegalArgumentException when the text is not an index Kiln can serve from
     */
    public static PackIndex parse(final URI location, final String json) {
        JsonObject root = parseRoot(json);
        JsonElement schema = root.get("schema");
        if (schema == null || !schema.isJsonPrimitive() || !SCHEMAS.contains(schema.getAsString())) {
            throw new IllegalArgumentException(String.format(UNKNOWN_SCHEMA, schema, String.join(", ", SCHEMAS)));
        }

        JsonElement listed = root.get("packs");
        if (listed == null || !listed.isJsonObject()) {
            throw new IllegalArgumentException(NO_PACKS);
        }

        Map<String, JavaPack> packs = new LinkedHashMap<>();
        Map<String, JavaPack> byName = new HashMap<>();
        Map<String, JavaPack> byPrefix = new HashMap<>();
        for (Map.Entry<String, JsonElement> element : listed.getAsJsonObject().entrySet()) {
            Optional<JavaPack> parsed = parseEntry(location, element.getKey(), element.getValue());
            if (parsed.isEmpty()) {
                continue;
            }

            JavaPack entry = parsed.get();
            packs.put(entry.id(), entry);
            for (String server : entry.servers()) {
                boolean prefix = server.endsWith(WILDCARD);
                String key = prefix ? server.substring(0, server.length() - WILDCARD.length()) : server;
                JavaPack taken = (prefix ? byPrefix : byName).putIfAbsent(key, entry);
                if (taken != null) {
                    throw new IllegalArgumentException(String.format(LISTED_TWICE, server, taken.id(), entry.id()));
                }
            }
        }

        List<Map.Entry<String, JavaPack>> prefixes = new ArrayList<>(byPrefix.entrySet());
        prefixes.sort(Comparator.comparingInt((Map.Entry<String, JavaPack> prefix) -> prefix.getKey().length()).reversed());

        // Map.copyOf would lose the order the index lists the packs in.
        return new PackIndex(Collections.unmodifiableMap(packs), Map.copyOf(byName), List.copyOf(prefixes));
    }

    /**
     * Find the pack a server wears: its own name first, then the longest matching prefix.
     *
     * @param server a server name on the proxy
     * @return the pack, or empty when no pack lists the server
     */
    public Optional<JavaPack> forServer(final String server) {
        String name = server.toLowerCase(Locale.ROOT);
        JavaPack exact = this.byName.get(name);
        if (exact != null) {
            return Optional.of(exact);
        }

        for (Map.Entry<String, JavaPack> prefix : this.byPrefix) {
            if (name.startsWith(prefix.getKey())) {
                return Optional.of(prefix.getValue());
            }
        }

        return Optional.empty();
    }

    /**
     * @param id a pack's id
     * @return that pack, or empty when the index has no Java zip for it
     */
    public Optional<JavaPack> pack(final String id) {
        return Optional.ofNullable(this.packs.get(id));
    }

    /**
     * Find the compat build of a pack.
     *
     * @param pack a pack of this index
     * @return its compat build, or empty when the index has none, or when it is one already
     */
    public Optional<JavaPack> compatOf(final JavaPack pack) {
        if (pack.id().endsWith(COMPAT_SUFFIX)) {
            return Optional.empty();
        }

        return Optional.ofNullable(this.packs.get(pack.id() + COMPAT_SUFFIX));
    }

    /**
     * @return every pack, in the order the index lists them
     */
    public List<JavaPack> packs() {
        return List.copyOf(this.packs.values());
    }

    /**
     * @return whether the index holds no pack at all
     */
    public boolean isEmpty() {
        return this.packs.isEmpty();
    }

    private static JsonObject parseRoot(final String json) {
        try {
            JsonElement root = JsonParser.parseString(json);
            if (root.isJsonObject()) {
                return root.getAsJsonObject();
            }
        } catch (final JsonParseException exception) {
            throw new IllegalArgumentException(NOT_AN_OBJECT, exception);
        }

        throw new IllegalArgumentException(NOT_AN_OBJECT);
    }

    private static Optional<JavaPack> parseEntry(final URI location, final String id, final JsonElement element) {
        if (!element.isJsonObject()) {
            throw new IllegalArgumentException(String.format(MISSING, id, "fields"));
        }

        JsonObject pack = element.getAsJsonObject();
        // Schema 2 keeps the Java zip in its own object, next to the Bedrock pack.
        boolean schemaTwo = pack.has("java") && pack.get("java").isJsonObject();
        if (!schemaTwo && !pack.has("file")) {
            return Optional.empty();
        }

        JsonObject java = schemaTwo ? pack.getAsJsonObject("java") : pack;
        String version = requireString(id, pack, "version");
        String file = requireString(id, java, "file");
        String sha1 = requireString(id, java, "sha1").toLowerCase(Locale.ROOT);
        if (!SHA1.matcher(sha1).matches()) {
            throw new IllegalArgumentException(String.format(BAD_SHA1, id));
        }

        URI url;
        try {
            url = location.resolve(file);
        } catch (final IllegalArgumentException exception) {
            throw new IllegalArgumentException(String.format(BAD_URL, id, file), exception);
        }

        String scheme = url.getScheme();
        if (scheme == null || !(scheme.equalsIgnoreCase("https") || scheme.equalsIgnoreCase("http"))) {
            throw new IllegalArgumentException(String.format(BAD_URL, id, url));
        }

        return Optional.of(new JavaPack(id, parseServers(id, pack), version, url, sha1));
    }

    private static List<String> parseServers(final String id, final JsonObject pack) {
        JsonElement listed = pack.get("servers");
        if (listed == null || !listed.isJsonArray()) {
            throw new IllegalArgumentException(String.format(MISSING, id, "servers"));
        }

        JsonArray array = listed.getAsJsonArray();
        List<String> servers = new ArrayList<>(array.size());
        for (JsonElement element : array) {
            String server = element.isJsonPrimitive() ? element.getAsString().toLowerCase(Locale.ROOT) : "";
            if (!SERVER.matcher(server).matches()) {
                throw new IllegalArgumentException(String.format(BAD_SERVER, id, element));
            }

            servers.add(server);
        }

        return List.copyOf(servers);
    }

    private static String requireString(final String id, final JsonObject pack, final String field) {
        JsonElement value = pack.get(field);
        if (value == null || !value.isJsonPrimitive() || value.getAsString().isBlank()) {
            throw new IllegalArgumentException(String.format(MISSING, id, field));
        }

        return value.getAsString();
    }
}
