package dev.vertcode.kiln.item;

import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Optional;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.jspecify.annotations.NullMarked;

import dev.vertcode.kiln.pack.PackTree;

/**
 * The Bedrock look of a worn armor piece. Java draws a worn piece with the equipment asset its
 * {@code equippable} component names ({@code assets/<namespace>/equipment/<path>.json}); Bedrock
 * draws a worn custom item only through an attachable. This writes the attachable the way
 * Bedrock's own armor does: its humanoid armor geometry and armor render controller, with the
 * asset's texture, which uses the same 64 by 32 layout on both editions.
 */
@NullMarked
public final class ArmorAttachables {

    private static final String HUMANOID = "humanoid";
    private static final String LEGGINGS_LAYER = "humanoid_leggings";

    private ArmorAttachables() {
    }

    /** The four armor slots, with what Bedrock's own armor uses for each. */
    public enum Piece {

        HELMET("helmet", "variable.helmet_layer_visible = 0.0;"),
        CHESTPLATE("chestplate", "variable.chest_layer_visible = 0.0;"),
        LEGGINGS("leggings", "variable.leg_layer_visible = 0.0;"),
        BOOTS("boots", "variable.boot_layer_visible = 0.0;");

        private final String name;
        private final String setup;

        Piece(final String name, final String setup) {
            this.name = name;
            this.setup = setup;
        }

        /**
         * @return the piece's Bedrock geometry
         */
        public String geometry() {
            return "geometry.humanoid.armor." + this.name;
        }

        /**
         * @return the equipment layer the piece is drawn from
         */
        public String layer() {
            return this == LEGGINGS ? LEGGINGS_LAYER : HUMANOID;
        }

        /**
         * Find the slot from the Java item, {@code minecraft:diamond_chestplate}, or failing that
         * from the model id, {@code demo:armor/ruby/chestplate}.
         *
         * @param item the custom item
         * @return the slot, empty when neither says
         */
        public static Optional<Piece> of(final CustomItem item) {
            return named(item.javaItem()).or(() -> named(item.itemModel()));
        }

        private static Optional<Piece> named(final String id) {
            String lower = id.toLowerCase(Locale.ROOT);
            if (lower.endsWith("helmet") || lower.endsWith("_cap")) {
                return Optional.of(HELMET);
            }

            if (lower.endsWith("chestplate") || lower.endsWith("tunic")) {
                return Optional.of(CHESTPLATE);
            }

            if (lower.endsWith("leggings") || lower.endsWith("pants")) {
                return Optional.of(LEGGINGS);
            }

            if (lower.endsWith("boots")) {
                return Optional.of(BOOTS);
            }

            return Optional.empty();
        }
    }

    /**
     * Read the texture of an equipment asset's layer.
     *
     * @param tree the merged pack
     * @param asset the equipment asset, {@code demo:ruby}
     * @param layer the layer, {@code humanoid} or {@code humanoid_leggings}
     * @return the texture's path in the pack, empty when the asset, the layer or the texture is missing
     */
    public static Optional<String> texture(final PackTree tree, final String asset, final String layer) {
        String namespace = asset.substring(0, asset.indexOf(':'));
        String path = asset.substring(asset.indexOf(':') + 1);
        Optional<byte[]> file = tree.file("assets/" + namespace + "/equipment/" + path + ".json");
        if (file.isEmpty()) {
            return Optional.empty();
        }

        JsonObject root = JsonParser.parseString(new String(file.get(), StandardCharsets.UTF_8)).getAsJsonObject();
        JsonObject layers = root.has("layers") ? root.getAsJsonObject("layers") : new JsonObject();
        JsonElement entries = layers.get(layer);
        if (!(entries instanceof JsonArray array) || array.isEmpty()) {
            return Optional.empty();
        }

        JsonObject first = array.get(0).getAsJsonObject();
        if (!first.has("texture")) {
            return Optional.empty();
        }

        String texture = first.get("texture").getAsString();
        String textureNamespace = texture.contains(":") ? texture.substring(0, texture.indexOf(':')) : "minecraft";
        String texturePath = texture.contains(":") ? texture.substring(texture.indexOf(':') + 1) : texture;
        String png = "assets/" + textureNamespace + "/textures/entity/equipment/" + layer + "/" + texturePath + ".png";
        return tree.has(png) ? Optional.of(png) : Optional.empty();
    }

    /**
     * @param identifier the Bedrock item id
     * @param piece the slot
     * @param texture the texture's path in the Bedrock pack, without {@code .png}
     * @return the attachable
     */
    public static JsonObject attachable(final String identifier, final Piece piece, final String texture) {
        JsonObject materials = new JsonObject();
        materials.addProperty("default", "armor");
        materials.addProperty("enchanted", "armor_enchanted");
        JsonObject textures = new JsonObject();
        textures.addProperty("default", texture);
        textures.addProperty("enchanted", "textures/misc/enchanted_actor_glint");
        JsonObject geometry = new JsonObject();
        geometry.addProperty("default", piece.geometry());
        JsonObject scripts = new JsonObject();
        scripts.addProperty("parent_setup", piece.setup);
        JsonArray controllers = new JsonArray();
        controllers.add("controller.render.armor");

        JsonObject description = new JsonObject();
        description.addProperty("identifier", identifier);
        description.add("materials", materials);
        description.add("textures", textures);
        description.add("geometry", geometry);
        description.add("scripts", scripts);
        description.add("render_controllers", controllers);
        JsonObject body = new JsonObject();
        body.add("description", description);
        JsonObject attachable = new JsonObject();
        attachable.addProperty("format_version", "1.10.0");
        attachable.add("minecraft:attachable", body);
        return attachable;
    }
}
