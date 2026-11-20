package dev.vertcode.kiln.item;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.jspecify.annotations.NullMarked;

import dev.vertcode.kiln.pack.PackTree;

/**
 * A Java block or item model with its parents followed: the textures it names and, for a 3D model,
 * its cubes. A model whose parents end at {@code item/generated} or {@code item/handheld} is flat:
 * its picture is its {@code layer0} texture with the higher layers drawn over it.
 *
 * @param id the model's id, {@code demo:item/gem/ruby_gem}
 * @param textures every texture key with the texture id it resolves to
 * @param elements the cubes, empty for a flat model
 * @param flat whether the model is a flat item
 * @param handheld whether it is held like a tool
 * @param display how it is placed in each context ({@code thirdperson_righthand}, {@code head},
 *     ...), the nearest model in the parent chain winning each context
 */
@NullMarked
public record JavaModel(
    String id,
    Map<String, String> textures,
    List<ModelElement> elements,
    boolean flat,
    boolean handheld,
    Map<String, DisplayTransform> display
) {

    private static final Set<String> FLAT_ROOTS = Set.of("minecraft:item/generated", "minecraft:builtin/generated", "item/generated", "builtin/generated");
    private static final Set<String> HANDHELD = Set.of("minecraft:item/handheld", "item/handheld", "minecraft:item/handheld_rod", "item/handheld_rod");

    /**
     * Read a model and its parents from the pack.
     *
     * @param tree the merged pack
     * @param id the model id
     * @return the model, or empty when it or a parent it needs is not in the pack
     */
    public static Optional<JavaModel> read(final PackTree tree, final String id) {
        Map<String, String> textures = new LinkedHashMap<>();
        Map<String, DisplayTransform> display = new LinkedHashMap<>();
        List<ModelElement> elements = null;
        boolean flat = false;
        boolean handheld = false;
        Set<String> seen = new HashSet<>();
        String current = id;
        while (current != null && seen.add(current)) {
            if (FLAT_ROOTS.contains(current)) {
                flat = true;
                break;
            }

            if (HANDHELD.contains(current)) {
                handheld = true;
            }

            Optional<byte[]> bytes = tree.file(modelPath(current));
            if (bytes.isEmpty()) {
                if (handheld || current.endsWith("item/handheld")) {
                    flat = true;
                    break;
                }

                if (current.startsWith("minecraft:") || !current.contains(":")) {
                    // A vanilla parent that is not in the pack, such as block/cube_all: its cubes are
                    // a full block.
                    if (elements == null) {
                        elements = List.of(ModelElement.fullBlock());
                    }

                    break;
                }

                return Optional.empty();
            }

            JsonObject model = JsonParser.parseString(new String(bytes.get(), StandardCharsets.UTF_8)).getAsJsonObject();
            if (model.has("textures")) {
                for (Map.Entry<String, JsonElement> texture : model.getAsJsonObject("textures").entrySet()) {
                    textures.putIfAbsent(texture.getKey(), texture.getValue().getAsString());
                }
            }

            if (model.has("display")) {
                for (Map.Entry<String, JsonElement> context : model.getAsJsonObject("display").entrySet()) {
                    display.putIfAbsent(context.getKey(), DisplayTransform.parse(context.getValue().getAsJsonObject()));
                }
            }

            if (elements == null && model.has("elements")) {
                elements = parseElements(model.getAsJsonArray("elements"));
            }

            current = model.has("parent") ? qualify(model.get("parent").getAsString()) : null;
        }

        Map<String, String> resolved = new LinkedHashMap<>();
        for (String key : textures.keySet()) {
            resolveTexture(textures, key).ifPresent(texture -> resolved.put(key, qualify(texture)));
        }

        boolean isFlat = flat && elements == null;
        return Optional.of(new JavaModel(id, resolved, elements == null ? List.of() : elements, isFlat, handheld, Map.copyOf(display)));
    }

    /**
     * @param id a model id
     * @return its file in the pack, {@code assets/demo/models/item/gem/ruby_gem.json}
     */
    public static String modelPath(final String id) {
        String qualified = qualify(id);
        String namespace = qualified.substring(0, qualified.indexOf(':'));
        return "assets/" + namespace + "/models/" + qualified.substring(qualified.indexOf(':') + 1) + ".json";
    }

    /**
     * @param id a texture id
     * @return its file in the pack, {@code assets/demo/textures/item/gem.png}
     */
    public static String texturePath(final String id) {
        String qualified = qualify(id);
        String namespace = qualified.substring(0, qualified.indexOf(':'));
        return "assets/" + namespace + "/textures/" + qualified.substring(qualified.indexOf(':') + 1) + ".png";
    }

    /**
     * @param id an id that may leave out its namespace
     * @return it with {@code minecraft:} added when it had none
     */
    public static String qualify(final String id) {
        return id.contains(":") ? id : "minecraft:" + id;
    }

    /**
     * @return the flat model's layers in order, {@code layer0} first
     */
    public List<String> layers() {
        List<String> layers = new ArrayList<>();
        for (int i = 0; this.textures.containsKey("layer" + i); i++) {
            layers.add(this.textures.get("layer" + i));
        }

        return layers;
    }

    private static Optional<String> resolveTexture(final Map<String, String> textures, final String key) {
        String value = textures.get(key);
        Set<String> seen = new HashSet<>();
        while (value != null && value.startsWith("#") && seen.add(value)) {
            value = textures.get(value.substring(1));
        }

        return value == null || value.startsWith("#") ? Optional.empty() : Optional.of(value);
    }

    private static List<ModelElement> parseElements(final JsonArray array) {
        List<ModelElement> elements = new ArrayList<>();
        for (JsonElement element : array) {
            elements.add(ModelElement.parse(element.getAsJsonObject()));
        }

        return elements;
    }
}
