package dev.vertcode.kiln.item;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.jspecify.annotations.NullMarked;

import dev.vertcode.kiln.check.Issue;
import dev.vertcode.kiln.config.ItemSettings;
import dev.vertcode.kiln.pack.PackTree;

/**
 * Finds every custom item in a Java pack, both kinds:
 * <ul>
 * <li>item models (1.21.4 and later): every {@code assets/<namespace>/items/<path>.json} outside the
 *     {@code minecraft} namespace;</li>
 * <li>legacy overrides: every {@code custom_model_data} override in
 *     {@code assets/minecraft/models/item/<item>.json}.</li>
 * </ul>
 * An item definition that switches between models (select, condition, range dispatch) is drawn with
 * its fallback, or its first model when it has none; Bedrock has no such switches.
 */
@NullMarked
public final class JavaItems {

    private static final String ITEMS_FOLDER = "/items/";
    private static final String LEGACY_FOLDER = "assets/minecraft/models/item/";

    private JavaItems() {
    }

    /**
     * @param tree the merged pack
     * @param settings which Java item a model rides on
     * @param issues where to note items that could not be read
     * @return every custom item
     */
    public static List<CustomItem> find(final PackTree tree, final ItemSettings settings, final List<Issue> issues) {
        List<CustomItem> items = new ArrayList<>();
        for (Map.Entry<String, byte[]> file : tree.files().entrySet()) {
            String path = file.getKey();
            if (!path.endsWith(".json") || !path.startsWith("assets/")) {
                continue;
            }

            try {
                if (path.startsWith(LEGACY_FOLDER)) {
                    legacy(path, file.getValue(), items);
                } else if (path.contains(ITEMS_FOLDER) && !path.startsWith("assets/minecraft/")) {
                    modern(path, file.getValue(), settings, items, issues);
                }
            } catch (final RuntimeException exception) {
                issues.add(Issue.error(path, "could not be read: " + exception.getMessage()));
            }
        }

        return items;
    }

    private static void modern(final String path, final byte[] bytes, final ItemSettings settings, final List<CustomItem> items, final List<Issue> issues) {
        String namespace = path.substring("assets/".length(), path.indexOf('/', "assets/".length()));
        String id = namespace + ":" + path.substring(path.indexOf(ITEMS_FOLDER) + ITEMS_FOLDER.length(), path.length() - ".json".length());
        JsonObject root = JsonParser.parseString(new String(bytes, StandardCharsets.UTF_8)).getAsJsonObject();
        Optional<String> model = modelOf(root.get("model"));
        if (model.isEmpty()) {
            issues.add(Issue.note(path, "has no plain model Bedrock can show, so it stays Java only"));
            return;
        }

        List<String> bases = settings.basesOf(id);
        for (int i = 0; i < bases.size(); i++) {
            items.add(new CustomItem(bases.get(i), id, OptionalInt.empty(), JavaModel.qualify(model.get()), i > 0));
        }
    }

    private static void legacy(final String path, final byte[] bytes, final List<CustomItem> items) {
        JsonObject root = JsonParser.parseString(new String(bytes, StandardCharsets.UTF_8)).getAsJsonObject();
        if (!root.has("overrides")) {
            return;
        }

        String item = "minecraft:" + path.substring(LEGACY_FOLDER.length(), path.length() - ".json".length());
        for (JsonElement element : root.getAsJsonArray("overrides")) {
            JsonObject override = element.getAsJsonObject();
            JsonObject predicate = override.has("predicate") ? override.getAsJsonObject("predicate") : new JsonObject();
            if (!predicate.has("custom_model_data") || predicate.size() != 1) {
                continue;
            }

            int number = predicate.get("custom_model_data").getAsInt();
            items.add(new CustomItem(item, item, OptionalInt.of(number), JavaModel.qualify(override.get("model").getAsString())));
        }
    }

    /**
     * @param model an item definition's {@code model} entry
     * @return the model it draws, following switches to their fallback
     */
    private static Optional<String> modelOf(final JsonElement model) {
        if (model == null || !model.isJsonObject()) {
            return Optional.empty();
        }

        JsonObject object = model.getAsJsonObject();
        String type = object.has("type") ? object.get("type").getAsString().replace("minecraft:", "") : "";
        switch (type) {
            case "model":
                return Optional.of(object.get("model").getAsString());
            case "select", "range_dispatch":
                if (object.has("fallback")) {
                    return modelOf(object.get("fallback"));
                }

                String list = "select".equals(type) ? "cases" : "entries";
                if (object.has(list) && !object.getAsJsonArray(list).isEmpty()) {
                    return modelOf(object.getAsJsonArray(list).get(0).getAsJsonObject().get("model"));
                }

                return Optional.empty();
            case "condition":
                return modelOf(object.get("on_false")).or(() -> modelOf(object.get("on_true")));
            case "composite":
                if (object.has("models") && !object.getAsJsonArray("models").isEmpty()) {
                    return modelOf(object.getAsJsonArray("models").get(0));
                }

                return Optional.empty();
            default:
                return Optional.empty();
        }
    }
}
