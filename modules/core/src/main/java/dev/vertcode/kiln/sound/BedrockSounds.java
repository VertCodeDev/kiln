package dev.vertcode.kiln.sound;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.jspecify.annotations.NullMarked;

import dev.vertcode.kiln.check.Issue;
import dev.vertcode.kiln.pack.PackTree;

/**
 * Turns the custom sounds of a Java pack into Bedrock sounds. Every event in
 * {@code assets/<namespace>/sounds.json} outside {@code minecraft} becomes a Bedrock sound under the
 * same name ({@code demo:pop}), because Geyser plays a sound it has no mapping for under its
 * Java name, with only {@code minecraft:} taken off. The {@code .ogg} files go to
 * {@code sounds/kiln/<namespace>/}; Bedrock plays Ogg Vorbis like Java does.
 * <p>
 * Vanilla events a pack replaces ({@code minecraft:...}) are left to Geyser, which maps them onto
 * Bedrock's own sounds.
 */
@NullMarked
public final class BedrockSounds {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private static final String SOUNDS_FILE = "/sounds.json";

    private BedrockSounds() {
    }

    /**
     * @param tree the merged pack
     * @param files the Bedrock pack's files, which this adds to
     * @param issues where to note sounds that could not be converted
     */
    public static void write(final PackTree tree, final Map<String, byte[]> files, final List<Issue> issues) {
        JsonObject definitions = new JsonObject();
        for (Map.Entry<String, byte[]> file : tree.files().entrySet()) {
            String path = file.getKey();
            if (!path.startsWith("assets/") || !path.endsWith(SOUNDS_FILE) || path.startsWith("assets/minecraft/")) {
                continue;
            }

            String namespace = path.substring("assets/".length(), path.length() - SOUNDS_FILE.length());
            if (namespace.contains("/")) {
                continue;
            }

            JsonObject events;
            try {
                events = JsonParser.parseString(new String(file.getValue(), StandardCharsets.UTF_8)).getAsJsonObject();
            } catch (final RuntimeException exception) {
                issues.add(Issue.error(path, "is not valid JSON: " + exception.getMessage()));
                continue;
            }

            for (Map.Entry<String, JsonElement> event : events.entrySet()) {
                JsonObject definition = definition(tree, namespace, event.getKey(), event.getValue().getAsJsonObject(), files, issues);
                if (!definition.getAsJsonArray("sounds").isEmpty()) {
                    definitions.add(namespace + ":" + event.getKey(), definition);
                }
            }
        }

        if (definitions.isEmpty()) {
            return;
        }

        JsonObject root = new JsonObject();
        root.addProperty("format_version", "1.14.0");
        root.add("sound_definitions", definitions);
        files.put("sounds/sound_definitions.json", (GSON.toJson(root) + "\n").getBytes(StandardCharsets.UTF_8));
    }

    private static JsonObject definition(
        final PackTree tree,
        final String namespace,
        final String event,
        final JsonObject java,
        final Map<String, byte[]> files,
        final List<Issue> issues
    ) {
        JsonArray sounds = new JsonArray();
        JsonArray listed = java.has("sounds") ? java.getAsJsonArray("sounds") : new JsonArray();
        for (JsonElement element : listed) {
            JsonObject sound = element.isJsonObject() ? element.getAsJsonObject() : new JsonObject();
            String name = element.isJsonObject() ? sound.get("name").getAsString() : element.getAsString();
            if (sound.has("type") && "event".equals(sound.get("type").getAsString())) {
                issues.add(Issue.note(namespace + ":" + event, "plays another event (" + name + "), which Bedrock cannot; it is left out"));
                continue;
            }

            String soundNamespace = name.contains(":") ? name.substring(0, name.indexOf(':')) : "minecraft";
            String soundPath = name.contains(":") ? name.substring(name.indexOf(':') + 1) : name;
            String javaFile = "assets/" + soundNamespace + "/sounds/" + soundPath + ".ogg";
            byte[] bytes = tree.file(javaFile).orElse(null);
            if (bytes == null) {
                if (!"minecraft".equals(soundNamespace)) {
                    issues.add(Issue.warning(namespace + ":" + event, javaFile + " is not in the pack"));
                }

                continue;
            }

            String bedrockPath = "sounds/kiln/" + soundNamespace + "/" + soundPath;
            files.put(bedrockPath + ".ogg", bytes);
            JsonObject entry = new JsonObject();
            entry.addProperty("name", bedrockPath);
            copy(sound, entry, "volume");
            copy(sound, entry, "pitch");
            copy(sound, entry, "weight");
            if (sound.has("stream")) {
                entry.addProperty("stream", sound.get("stream").getAsBoolean());
            }

            sounds.add(entry);
        }

        JsonObject definition = new JsonObject();
        definition.addProperty("category", "neutral");
        definition.add("sounds", sounds);
        return definition;
    }

    private static void copy(final JsonObject from, final JsonObject to, final String key) {
        if (from.has(key)) {
            to.add(key, from.get(key));
        }
    }
}
