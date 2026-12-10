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
 * @param extra whether {@code javaItem} is one of the model's other items, not its main one; Bedrock
 *     needs its own id for each, so the id ends in the item's name
 */
@NullMarked
public record CustomItem(String javaItem, String itemModel, OptionalInt customModelData, String model, boolean extra) {

    /**
     * An item on its main Java item.
     *
     * @param javaItem the Java item it rides on
     * @param itemModel the item model id, or the base item's own model for a legacy entry
     * @param customModelData the legacy {@code custom_model_data} number, empty for an item model
     * @param model the model that draws it
     */
    public CustomItem(final String javaItem, final String itemModel, final OptionalInt customModelData, final String model) {
        this(javaItem, itemModel, customModelData, model, false);
    }

    /**
     * @return the id Bedrock knows the item by, the same for every build:
     *     {@code demo:gem_ruby_gem}, {@code demo:gem_ruby_gem__on_emerald} on another item, or
     *     {@code kiln:paper_cmd_1001} for a legacy one
     */
    public String bedrockIdentifier() {
        if (this.customModelData.isPresent()) {
            String item = this.javaItem.substring(this.javaItem.indexOf(':') + 1);
            return "kiln:" + item + "_cmd_" + this.customModelData.getAsInt();
        }

        String namespace = this.itemModel.substring(0, this.itemModel.indexOf(':'));
        String path = this.itemModel.substring(this.itemModel.indexOf(':') + 1);
        String id = namespace + ":" + clean(path);
        if (this.extra) {
            id += "__on_" + clean(this.javaItem.substring(this.javaItem.indexOf(':') + 1));
        }

        return id;
    }

    /**
     * @return the key of the item's icon in Bedrock's {@code item_texture.json}
     */
    public String iconKey() {
        return this.bedrockIdentifier().replace(':', '.');
    }

    /**
     * @return the file name part of the item's attachable, {@code demo_gem_ruby_gem}; on another
     *     item it gets a short tag, not the item's name, as Bedrock warns about paths of 80
     *     characters or more
     */
    public String fileName() {
        if (!this.extra || this.customModelData.isPresent()) {
            return this.sharedName();
        }

        return this.sharedName() + "__" + Integer.toHexString(this.javaItem.hashCode() & 0xFFFFFF);
    }

    /**
     * @return the file name part of what looks the same on every item the model rides on (icon,
     *     geometry, texture, animations), so another item reuses the main one's files
     */
    public String sharedName() {
        if (this.customModelData.isPresent()) {
            return this.bedrockIdentifier().replace(':', '_');
        }

        String namespace = this.itemModel.substring(0, this.itemModel.indexOf(':'));
        return namespace + "_" + clean(this.itemModel.substring(this.itemModel.indexOf(':') + 1));
    }

    private static String clean(final String path) {
        return path.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_.]", "_");
    }
}
