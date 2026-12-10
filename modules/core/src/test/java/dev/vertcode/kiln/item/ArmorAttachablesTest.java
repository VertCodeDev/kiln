package dev.vertcode.kiln.item;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;
import java.util.TreeMap;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import dev.vertcode.kiln.check.Issue;
import dev.vertcode.kiln.config.ItemSettings;
import dev.vertcode.kiln.pack.PackTree;

class ArmorAttachablesTest {

    @Test
    void findsTheSlotFromTheItemThenTheId() {
        CustomItem chest = new CustomItem("minecraft:diamond_chestplate", "test:armor/ruby/top", OptionalInt.empty(), "test:item/a");
        CustomItem legs = new CustomItem("minecraft:paper", "test:armor/ruby/leggings", OptionalInt.empty(), "test:item/a");
        CustomItem none = new CustomItem("minecraft:paper", "test:armor/ruby/cape", OptionalInt.empty(), "test:item/a");

        assertEquals(ArmorAttachables.Piece.CHESTPLATE, ArmorAttachables.Piece.of(chest).orElseThrow());
        assertEquals(ArmorAttachables.Piece.LEGGINGS, ArmorAttachables.Piece.of(legs).orElseThrow());
        assertTrue(ArmorAttachables.Piece.of(none).isEmpty());
    }

    @Test
    void writesAnArmorAttachableWithTheAssetsTexture() {
        Map<String, byte[]> pack = new TreeMap<>();
        pack.put("assets/test/items/armor/ruby/boots.json", bytes("{\"model\":{\"type\":\"model\",\"model\":\"test:item/armor/ruby/boots\"}}"));
        pack.put("assets/test/items/armor/ruby/leggings.json", bytes("{\"model\":{\"type\":\"model\",\"model\":\"test:item/armor/ruby/leggings\"}}"));
        pack.put("assets/test/models/item/armor/ruby/boots.json", bytes("{\"parent\":\"minecraft:item/generated\",\"textures\":{\"layer0\":\"test:item/boots\"}}"));
        pack.put("assets/test/models/item/armor/ruby/leggings.json", bytes("{\"parent\":\"minecraft:item/generated\",\"textures\":{\"layer0\":\"test:item/boots\"}}"));
        pack.put("assets/test/textures/item/boots.png", png());
        pack.put("assets/test/equipment/ruby.json", bytes("{\"layers\":{\"humanoid\":[{\"texture\":\"test:ruby\"}],\"humanoid_leggings\":[{\"texture\":\"test:ruby_legs\"}]}}"));
        pack.put("assets/test/textures/entity/equipment/humanoid/ruby.png", png());
        pack.put("assets/test/textures/entity/equipment/humanoid_leggings/ruby_legs.png", png());
        PackTree tree = PackTree.of(pack);
        ItemSettings settings = new ItemSettings(true, "minecraft:paper", Map.of(), Map.of("test:armor/ruby/", "test:ruby"));
        List<Issue> issues = new ArrayList<>();
        Map<String, byte[]> files = new TreeMap<>();

        BedrockItems.write(tree, JavaItems.find(tree, settings, issues), settings, files, issues);

        assertTrue(issues.isEmpty(), issues::toString);
        JsonObject boots = read(files.get("attachables/kiln/test_armor_ruby_boots.json")).getAsJsonObject("minecraft:attachable").getAsJsonObject("description");
        assertEquals("test:armor_ruby_boots", boots.get("identifier").getAsString());
        assertEquals("geometry.humanoid.armor.boots", boots.getAsJsonObject("geometry").get("default").getAsString());
        assertEquals("textures/kiln/armor/test_ruby_humanoid", boots.getAsJsonObject("textures").get("default").getAsString());
        JsonObject legs = read(files.get("attachables/kiln/test_armor_ruby_leggings.json")).getAsJsonObject("minecraft:attachable").getAsJsonObject("description");
        assertEquals("textures/kiln/armor/test_ruby_humanoid_leggings", legs.getAsJsonObject("textures").get("default").getAsString());
        assertTrue(files.containsKey("textures/kiln/armor/test_ruby_humanoid.png"));
        assertTrue(files.containsKey("textures/kiln/armor/test_ruby_humanoid_leggings.png"));
        assertFalse(files.containsKey("textures/kiln/armor/test_ruby_legs.png"));
    }

    private static JsonObject read(final byte[] bytes) {
        return JsonParser.parseString(new String(bytes, StandardCharsets.UTF_8)).getAsJsonObject();
    }

    private static byte[] bytes(final String text) {
        return text.getBytes(StandardCharsets.UTF_8);
    }

    private static byte[] png() {
        try {
            java.awt.image.BufferedImage image = new java.awt.image.BufferedImage(16, 16, java.awt.image.BufferedImage.TYPE_INT_ARGB);
            image.setRGB(1, 1, 0xFFFF0000);
            java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
            javax.imageio.ImageIO.write(image, "png", out);
            return out.toByteArray();
        } catch (final java.io.IOException exception) {
            throw new java.io.UncheckedIOException(exception);
        }
    }
}
