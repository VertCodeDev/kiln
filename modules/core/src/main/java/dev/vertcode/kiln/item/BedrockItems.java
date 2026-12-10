package dev.vertcode.kiln.item;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

import javax.imageio.ImageIO;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import org.jspecify.annotations.NullMarked;

import dev.vertcode.kiln.check.Issue;
import dev.vertcode.kiln.config.ItemSettings;
import dev.vertcode.kiln.pack.PackTree;

/**
 * Writes the Bedrock side of every custom item: its icon in {@code item_texture.json}, and for a 3D
 * model its geometry, an attachable so it is held as the model, not as a flat picture, and the
 * animations that hold it where its Java {@code display} block says. It also
 * writes the Geyser item mappings (format 2), which tell Geyser which Bedrock item stands in for
 * which Java item model or {@code custom_model_data} number. A piece worn as armor gets an attachable
 * that draws it on the body with its equipment asset's texture instead.
 */
@NullMarked
public final class BedrockItems {

    /** Where the Geyser item mappings sit in the build output. */
    public static final String MAPPINGS_NAME = "geyser-mappings.json";

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    private BedrockItems() {
    }

    /**
     * @param tree the merged pack
     * @param items the custom items
     * @param settings the item settings, for the armor assets
     * @param files the Bedrock pack's files, which this adds to
     * @param issues where to note items that could not be converted
     * @return the Geyser mappings, or empty when there are no items
     */
    public static Optional<byte[]> write(final PackTree tree, final List<CustomItem> items, final ItemSettings settings, final Map<String, byte[]> files, final List<Issue> issues) {
        if (items.isEmpty()) {
            return Optional.empty();
        }

        JsonObject textureData = new JsonObject();
        Map<String, JsonArray> byJavaItem = new TreeMap<>();
        Map<String, JavaModel> models = new LinkedHashMap<>();
        for (CustomItem item : items) {
            Optional<JavaModel> model = Optional.ofNullable(models.get(item.model())).or(() -> JavaModel.read(tree, item.model()));
            if (model.isEmpty()) {
                issues.add(Issue.warning(item.model(), "the model of " + item.itemModel() + " is not in the pack, so Bedrock shows the plain item"));
                continue;
            }

            models.put(item.model(), model.get());
            Optional<BufferedImage> icon = ItemIcons.draw(tree, model.get());
            if (icon.isEmpty()) {
                issues.add(Issue.warning(item.model(), "a texture of this model is missing, so " + item.itemModel() + " has no Bedrock icon"));
                continue;
            }

            String iconPath = "textures/kiln/items/" + item.sharedName();
            files.put(iconPath + ".png", png(icon.get()));
            JsonObject entry = new JsonObject();
            entry.addProperty("textures", iconPath);
            textureData.add(item.iconKey(), entry);

            Optional<String> armor = settings.armorOf(item.itemModel());
            Optional<ArmorAttachables.Piece> piece = ArmorAttachables.Piece.of(item);
            if (armor.isPresent() && piece.isEmpty()) {
                issues.add(Issue.note(item.itemModel(), "has an armor asset but neither its item nor its id names a slot, so it is not drawn worn"));
            }

            if (armor.isPresent() && piece.isPresent()) {
                armor(tree, item, armor.get(), piece.get(), files, issues);
            } else if (!model.get().flat()) {
                attachable(tree, item, model.get(), files, issues);
            }

            byJavaItem.computeIfAbsent(item.javaItem(), key -> new JsonArray()).add(mapping(item, model.get()));
        }

        JsonObject itemTexture = new JsonObject();
        itemTexture.addProperty("resource_pack_name", "kiln");
        itemTexture.addProperty("texture_name", "atlas.items");
        itemTexture.add("texture_data", textureData);
        files.put("textures/item_texture.json", json(itemTexture));

        JsonObject mappingItems = new JsonObject();
        byJavaItem.forEach(mappingItems::add);
        JsonObject mappings = new JsonObject();
        mappings.addProperty("format_version", 2);
        mappings.add("items", mappingItems);
        return Optional.of(json(mappings));
    }

    private static JsonObject mapping(final CustomItem item, final JavaModel model) {
        JsonObject options = new JsonObject();
        options.addProperty("icon", item.iconKey());
        options.addProperty("display_handheld", model.handheld());
        options.addProperty("allow_offhand", true);
        options.addProperty("creative_category", "none");

        JsonObject entry = new JsonObject();
        if (item.customModelData().isPresent()) {
            entry.addProperty("type", "legacy");
            entry.addProperty("custom_model_data", item.customModelData().getAsInt());
        } else {
            entry.addProperty("type", "definition");
            entry.addProperty("model", item.itemModel());
        }

        entry.addProperty("bedrock_identifier", item.bedrockIdentifier());
        entry.add("bedrock_options", options);
        return entry;
    }

    private static void armor(final PackTree tree, final CustomItem item, final String asset, final ArmorAttachables.Piece piece, final Map<String, byte[]> files, final List<Issue> issues) {
        Optional<String> texture = ArmorAttachables.texture(tree, asset, piece.layer());
        if (texture.isEmpty()) {
            issues.add(Issue.warning(item.itemModel(), "the equipment asset " + asset + " or its " + piece.layer() + " texture is missing, so Bedrock does not draw it worn"));
            return;
        }

        String namespace = asset.substring(0, asset.indexOf(':'));
        String path = asset.substring(asset.indexOf(':') + 1).replaceAll("[^a-z0-9_]", "_");
        String bedrockTexture = "textures/kiln/armor/" + namespace + "_" + path + "_" + piece.layer();
        files.put(bedrockTexture + ".png", tree.file(texture.get()).orElseThrow());
        files.put("attachables/kiln/" + item.fileName() + ".json", json(ArmorAttachables.attachable(item.bedrockIdentifier(), piece, bedrockTexture)));
    }

    private static void attachable(final PackTree tree, final CustomItem item, final JavaModel model, final Map<String, byte[]> files, final List<Issue> issues) {
        String geometryId = "geometry.kiln." + item.sharedName();
        Optional<BedrockGeometry> geometry = BedrockGeometry.build(tree, model, geometryId);
        if (geometry.isEmpty()) {
            issues.add(Issue.warning(item.model(), "could not be turned into Bedrock geometry, so it is held as its icon"));
            return;
        }

        String texturePath = "textures/kiln/models/" + item.sharedName();
        files.put("models/entity/kiln/" + item.sharedName() + ".geo.json", json(geometry.get().geometry()));
        String animationPrefix = "animation.kiln." + item.sharedName();
        files.put("animations/kiln/" + item.sharedName() + ".animation.json", json(HeldAnimations.build(animationPrefix, model)));
        JsonObject[] held = HeldAnimations.attachableParts(animationPrefix);
        files.put(texturePath + ".png", png(geometry.get().texture()));

        JsonObject materials = new JsonObject();
        materials.addProperty("default", "entity_alphatest");
        materials.addProperty("enchanted", "entity_alphatest_glint");
        JsonObject textures = new JsonObject();
        textures.addProperty("default", texturePath);
        textures.addProperty("enchanted", "textures/misc/enchanted_item_glint");
        JsonObject geometries = new JsonObject();
        geometries.addProperty("default", geometryId);
        JsonArray controllers = new JsonArray();
        controllers.add("controller.render.item_default");

        JsonObject description = new JsonObject();
        description.addProperty("identifier", item.bedrockIdentifier());
        description.add("materials", materials);
        description.add("textures", textures);
        description.add("geometry", geometries);
        description.add("render_controllers", controllers);
        description.add("scripts", held[0]);
        description.add("animations", held[1]);
        JsonObject body = new JsonObject();
        body.add("description", description);
        JsonObject attachable = new JsonObject();
        attachable.addProperty("format_version", "1.10.0");
        attachable.add("minecraft:attachable", body);
        files.put("attachables/kiln/" + item.fileName() + ".json", json(attachable));
    }

    private static byte[] json(final JsonObject object) {
        return (GSON.toJson(object) + "\n").getBytes(StandardCharsets.UTF_8);
    }

    private static byte[] png(final BufferedImage image) {
        try {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            ImageIO.write(image, "png", bytes);
            return bytes.toByteArray();
        } catch (final IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }
}
