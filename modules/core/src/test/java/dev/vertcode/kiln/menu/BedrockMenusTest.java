package dev.vertcode.kiln.menu;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.image.BufferedImage;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import dev.vertcode.kiln.check.Issue;
import dev.vertcode.kiln.config.MenuSettings;
import dev.vertcode.kiln.font.FontArt;
import dev.vertcode.kiln.font.Glyph;
import dev.vertcode.kiln.pack.PackTree;

class BedrockMenusTest {

    @Test
    void markersAreUnknownColourCodesAndUnique() {
        assertEquals("§w§y§w§w§w§w§w§w§w§w§r", BedrockMenus.marker(0));
        assertEquals("§w§y§y§y§y§y§y§y§y§y§r", BedrockMenus.marker(255));
        assertEquals("§w§y§w§w§w§w§y§y§y§y§r", BedrockMenus.marker(15));
    }

    @Test
    void writesABackgroundForEachChestScreenAndTheMenusFile() {
        BufferedImage art = new BufferedImage(176, 166, BufferedImage.TYPE_INT_ARGB);
        art.setRGB(0, 0, 0xFFFFFFFF);
        art.setRGB(175, 0, 0xFFFFFFFF);
        FontArt font = new FontArt(List.of(new Glyph(0xE101, art, 166, 13, "test:font/shop.png")), Set.of(0xF808));
        MenuSettings shop = new MenuSettings("shop", "", Optional.empty(), Optional.empty(), 0, true);
        Map<String, byte[]> files = new TreeMap<>();
        List<Issue> issues = new ArrayList<>();

        byte[] manifest = BedrockMenus.write(PackTree.of(Map.of()), List.of(shop), font, files, issues).orElseThrow();

        assertTrue(files.containsKey("textures/kiln/menus/shop.png"));
        JsonObject screen = JsonParser.parseString(new String(files.get("ui/chest_screen.json"), StandardCharsets.UTF_8)).getAsJsonObject();
        for (String panel : BedrockMenus.PANELS) {
            assertTrue(screen.has(panel), panel);
        }

        assertTrue(screen.has("chest_label"));
        JsonObject menus = JsonParser.parseString(new String(manifest, StandardCharsets.UTF_8)).getAsJsonObject();
        assertEquals("", menus.getAsJsonArray("menus").get(0).getAsJsonObject().get("match").getAsString());
        assertEquals(2, menus.getAsJsonArray("strip").size());
    }
}
