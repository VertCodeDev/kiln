package dev.vertcode.kiln.config;

import java.util.LinkedHashMap;
import java.util.Map;

import org.jspecify.annotations.NullMarked;

/**
 * How custom items reach Bedrock: {@code bedrock.items:} in {@code kiln.yml}.
 * <p>
 * Since 1.21.4 any Java item can wear any item model, so the pack alone does not say which item a
 * model rides on; Geyser needs to know. {@code base} is the item the server puts custom models on,
 * and {@code bases} picks another for models whose id starts with a prefix.
 * <pre>
 * bedrock:
 *   items:
 *     base: minecraft:paper
 *     bases:
 *       "demo:tool/": minecraft:diamond_pickaxe
 * </pre>
 *
 * @param enabled whether custom items are converted at all
 * @param base the Java item custom models ride on
 * @param bases other Java items, by model id prefix; the longest prefix wins
 */
@NullMarked
public record ItemSettings(boolean enabled, String base, Map<String, String> bases) {

    /**
     * @param section the {@code bedrock.items:} block
     * @return its settings
     */
    public static ItemSettings parse(final Section section) {
        Map<String, String> bases = new LinkedHashMap<>();
        for (Map.Entry<String, Object> entry : section.section("bases").raw().entrySet()) {
            bases.put(entry.getKey(), String.valueOf(entry.getValue()));
        }

        return new ItemSettings(section.bool("enabled", true), section.string("base", "minecraft:paper"), bases);
    }

    /**
     * @param model an item model id
     * @return the Java item it rides on
     */
    public String baseOf(final String model) {
        String best = this.base;
        int length = -1;
        for (Map.Entry<String, String> entry : this.bases.entrySet()) {
            if (model.startsWith(entry.getKey()) && entry.getKey().length() > length) {
                best = entry.getValue();
                length = entry.getKey().length();
            }
        }

        return best.contains(":") ? best : "minecraft:" + best;
    }
}
