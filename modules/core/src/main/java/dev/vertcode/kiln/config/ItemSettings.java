package dev.vertcode.kiln.config;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.jspecify.annotations.NullMarked;

/**
 * How custom items reach Bedrock: {@code bedrock.items:} in {@code kiln.yml}.
 * <p>
 * Since 1.21.4 any Java item can wear any item model, so the pack alone does not say which item a
 * model rides on; Geyser needs to know. {@code base} is the item the server puts custom models on,
 * and {@code bases} picks another for models whose id starts with a prefix. A prefix can name a
 * list when the server puts the same models on more than one item: Geyser only finds a model on
 * the items it was told about.
 * <p>
 * {@code armor} names the equipment asset a worn piece is drawn with, by model id prefix, so
 * Bedrock players see it on the body and not only in the inventory.
 * <pre>
 * bedrock:
 *   items:
 *     base: minecraft:paper
 *     bases:
 *       "demo:tool/": minecraft:diamond_pickaxe
 *       "demo:egg/": [minecraft:paper, minecraft:egg]
 *     armor:
 *       "demo:armor/ruby/": demo:ruby
 * </pre>
 *
 * @param enabled whether custom items are converted at all
 * @param base the Java item custom models ride on
 * @param bases other Java items, by model id prefix; the longest prefix wins, the first item of a
 *     list is the main one
 * @param armor equipment asset ids, by model id prefix; the longest prefix wins
 */
@NullMarked
public record ItemSettings(boolean enabled, String base, Map<String, List<String>> bases, Map<String, String> armor) {

    /**
     * Settings without armor.
     *
     * @param enabled whether custom items are converted at all
     * @param base the Java item custom models ride on
     * @param bases other Java items, by model id prefix
     */
    public ItemSettings(final boolean enabled, final String base, final Map<String, List<String>> bases) {
        this(enabled, base, bases, Map.of());
    }

    /**
     * @param section the {@code bedrock.items:} block
     * @return its settings
     */
    public static ItemSettings parse(final Section section) {
        Map<String, List<String>> bases = new LinkedHashMap<>();
        for (Map.Entry<String, Object> entry : section.section("bases").raw().entrySet()) {
            List<String> items = new ArrayList<>();
            if (entry.getValue() instanceof List<?> list) {
                for (Object item : list) {
                    items.add(String.valueOf(item));
                }
            } else {
                items.add(String.valueOf(entry.getValue()));
            }

            if (items.isEmpty()) {
                throw new KilnConfigException(section.path() + ".bases." + entry.getKey() + " names no item");
            }

            bases.put(entry.getKey(), List.copyOf(items));
        }

        Map<String, String> armor = new LinkedHashMap<>();
        for (Map.Entry<String, Object> entry : section.section("armor").raw().entrySet()) {
            armor.put(entry.getKey(), String.valueOf(entry.getValue()));
        }

        return new ItemSettings(section.bool("enabled", true), section.string("base", "minecraft:paper"), bases, armor);
    }

    /**
     * @param model an item model id
     * @return the Java item it rides on
     */
    public String baseOf(final String model) {
        return this.basesOf(model).getFirst();
    }

    /**
     * @param model an item model id
     * @return every Java item it rides on, the main one first, each once
     */
    public List<String> basesOf(final String model) {
        List<String> best = List.of(this.base);
        int length = -1;
        for (Map.Entry<String, List<String>> entry : this.bases.entrySet()) {
            if (model.startsWith(entry.getKey()) && entry.getKey().length() > length) {
                best = entry.getValue();
                length = entry.getKey().length();
            }
        }

        return best.stream().map(ItemSettings::qualify).distinct().toList();
    }

    /**
     * @param model an item model id
     * @return the equipment asset it is worn with, if any
     */
    public Optional<String> armorOf(final String model) {
        String best = null;
        int length = -1;
        for (Map.Entry<String, String> entry : this.armor.entrySet()) {
            if (model.startsWith(entry.getKey()) && entry.getKey().length() > length) {
                best = entry.getValue();
                length = entry.getKey().length();
            }
        }

        return Optional.ofNullable(best).map(ItemSettings::qualify);
    }

    private static String qualify(final String id) {
        return id.contains(":") ? id : "minecraft:" + id;
    }
}
