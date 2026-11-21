package dev.vertcode.kiln.geyser;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.geysermc.geyser.api.item.custom.v2.CustomItemBedrockOptions;
import org.geysermc.geyser.api.item.custom.v2.CustomItemDefinition;
import org.geysermc.geyser.api.predicate.item.ItemRangeDispatchPredicate;
import org.geysermc.geyser.api.util.Identifier;
import org.jspecify.annotations.NullMarked;

/**
 * Reads the Geyser item mappings {@code kiln build} writes (Geyser's own format 2) and turns them
 * into definitions for Geyser's custom item API, so they need no file in Geyser's
 * {@code custom_mappings} folder.
 */
@NullMarked
public final class ItemMappings {

    private ItemMappings() {
    }

    /**
     * @param bytes a mappings file
     * @return every definition, with the Java item it belongs to
     */
    public static List<ItemMapping> read(final byte[] bytes) {
        List<ItemMapping> mappings = new ArrayList<>();
        JsonObject root = JsonParser.parseString(new String(bytes, StandardCharsets.UTF_8)).getAsJsonObject();
        JsonObject items = root.getAsJsonObject("items");
        for (Map.Entry<String, JsonElement> item : items.entrySet()) {
            for (JsonElement element : item.getValue().getAsJsonArray()) {
                JsonObject entry = element.getAsJsonObject();
                JsonObject options = entry.has("bedrock_options") ? entry.getAsJsonObject("bedrock_options") : new JsonObject();
                boolean legacy = "legacy".equals(entry.get("type").getAsString());
                String model = legacy ? item.getKey() : entry.get("model").getAsString();

                CustomItemBedrockOptions.Builder bedrock = CustomItemBedrockOptions.builder()
                    .allowOffhand(!options.has("allow_offhand") || options.get("allow_offhand").getAsBoolean())
                    .displayHandheld(options.has("display_handheld") && options.get("display_handheld").getAsBoolean());
                if (options.has("icon")) {
                    bedrock.icon(options.get("icon").getAsString());
                }

                CustomItemDefinition.Builder definition = CustomItemDefinition.builder(
                    Identifier.of(entry.get("bedrock_identifier").getAsString()),
                    Identifier.of(model)
                ).bedrockOptions(bedrock);
                if (legacy) {
                    definition.predicate(ItemRangeDispatchPredicate.legacyCustomModelData(entry.get("custom_model_data").getAsInt()));
                }

                mappings.add(new ItemMapping(item.getKey(), definition.build()));
            }
        }

        return mappings;
    }
}
