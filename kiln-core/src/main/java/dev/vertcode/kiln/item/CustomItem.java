package dev.vertcode.kiln.item;

import java.util.Locale;
import java.util.OptionalInt;

import org.jspecify.annotations.NullMarked;

/**
 * One custom item the Java pack draws, and how Geyser finds it on the item a player holds.
 *
 * @param javaItem the Java item it rides on, {@code minecraft:paper}
 * @param itemModel the item model id an item names in its {@code item_model} component, or the
 *     base item's own model for a legacy entry
 * @param customModelData the legacy {@code custom_model_data} number, empty for an item model
 * @param model the model that draws it
 */
@NullMarked
public record CustomItem(String javaItem, String itemModel, OptionalInt customModelData, String model) {

    /**
     * @return the id Bedrock knows the item by, the same for every build:
     *     {@code demo:gem_ruby_gem}, or {@code minecraft:paper_cmd_1001} for a legacy one
     */
    public String bedrockIdentifier() {
        if (this.customModelData.isPresent()) {
            String item = this.javaItem.substring(this.javaItem.indexOf(':') + 1);
            return "kiln:" + item + "_cmd_" + this.customModelData.getAsInt();
        }

        String namespace = this.itemModel.substring(0, this.itemModel.indexOf(':'));
        String path = this.itemModel.substring(this.itemModel.indexOf(':') + 1);
        return namespace + ":" + clean(path);
    }

    /**
     * @return the key of the item's icon in Bedrock's {@code item_texture.json}
     */
    public String iconKey() {
        return this.bedrockIdentifier().replace(':', '.');
    }

    /**
     * @return the file name part Bedrock files for this item use, {@code demo_gem_ruby_gem}
     */
    public String fileName() {
        return this.bedrockIdentifier().replace(':', '_');
    }

    private static String clean(final String path) {
        return path.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_.]", "_");
    }
}
