package dev.vertcode.kiln.item;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import org.junit.jupiter.api.Test;

import dev.vertcode.kiln.check.Issue;
import dev.vertcode.kiln.config.ItemSettings;
import dev.vertcode.kiln.pack.PackTree;

class JavaItemsTest {

    @Test
    void findsItemModelsSwitchFallbacksAndLegacyOverrides() {
        Map<String, byte[]> files = new TreeMap<>();
        files.put("assets/test/items/coin.json", bytes("{\"model\":{\"type\":\"minecraft:model\",\"model\":\"test:item/coin\"}}"));
        files.put("assets/test/items/tool/pick.json", bytes("{\"model\":{\"type\":\"select\",\"cases\":[],\"fallback\":{\"type\":\"model\",\"model\":\"test:item/pick\"}}}"));
        files.put("assets/minecraft/items/paper.json", bytes("{\"model\":{\"type\":\"model\",\"model\":\"item/paper\"}}"));
        files.put("assets/minecraft/models/item/paper.json", bytes("{\"overrides\":[{\"predicate\":{\"custom_model_data\":7},\"model\":\"test:item/gem\"}]}"));
        ItemSettings settings = new ItemSettings(true, "minecraft:paper", Map.of("test:tool/", List.of("minecraft:diamond_pickaxe")));
        List<Issue> issues = new ArrayList<>();

        List<CustomItem> items = JavaItems.find(PackTree.of(files), settings, issues);

        assertEquals(3, items.size());
        CustomItem coin = items.stream().filter(item -> item.itemModel().equals("test:coin")).findFirst().orElseThrow();
        assertEquals("minecraft:paper", coin.javaItem());
        assertEquals("test:coin", coin.bedrockIdentifier());
        CustomItem pick = items.stream().filter(item -> item.itemModel().equals("test:tool/pick")).findFirst().orElseThrow();
        assertEquals("minecraft:diamond_pickaxe", pick.javaItem());
        assertEquals("test:tool_pick", pick.bedrockIdentifier());
        CustomItem gem = items.stream().filter(item -> item.customModelData().isPresent()).findFirst().orElseThrow();
        assertEquals(7, gem.customModelData().getAsInt());
        assertEquals("kiln:paper_cmd_7", gem.bedrockIdentifier());
        assertTrue(issues.isEmpty());
    }

    @Test
    void writesOneItemPerBaseWithItsOwnBedrockId() {
        Map<String, byte[]> files = new TreeMap<>();
        files.put("assets/test/items/egg/ruby.json", bytes("{\"model\":{\"type\":\"model\",\"model\":\"test:item/egg/ruby\"}}"));
        ItemSettings settings = new ItemSettings(true, "minecraft:paper", Map.of("test:egg/", List.of("minecraft:paper", "egg", "minecraft:paper")));
        List<Issue> issues = new ArrayList<>();

        List<CustomItem> items = JavaItems.find(PackTree.of(files), settings, issues);

        assertEquals(2, items.size());
        assertEquals("minecraft:paper", items.get(0).javaItem());
        assertEquals("test:egg_ruby", items.get(0).bedrockIdentifier());
        assertEquals("minecraft:egg", items.get(1).javaItem());
        assertEquals("test:egg_ruby__on_egg", items.get(1).bedrockIdentifier());
        assertEquals("test_egg_ruby", items.get(1).sharedName());
        assertEquals(items.get(0).fileName(), items.get(1).sharedName());
        assertNotEquals(items.get(0).fileName(), items.get(1).fileName());
        assertEquals("test:egg/ruby", items.get(1).itemModel());
    }

    private static byte[] bytes(final String text) {
        return text.getBytes(StandardCharsets.UTF_8);
    }
}
