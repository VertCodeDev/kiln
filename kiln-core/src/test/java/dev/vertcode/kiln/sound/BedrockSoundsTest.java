package dev.vertcode.kiln.sound;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import dev.vertcode.kiln.check.Issue;
import dev.vertcode.kiln.pack.PackTree;

class BedrockSoundsTest {

    @Test
    void customEventsKeepTheirJavaNameAndVanillaOnesAreLeftToGeyser() {
        Map<String, byte[]> pack = new TreeMap<>();
        pack.put("assets/test/sounds.json", "{\"ui.pop\":{\"sounds\":[{\"name\":\"test:ui/pop\",\"volume\":0.5}]}}".getBytes(StandardCharsets.UTF_8));
        pack.put("assets/test/sounds/ui/pop.ogg", new byte[] {1, 2, 3});
        pack.put("assets/minecraft/sounds.json", "{\"block.chest.open\":{\"sounds\":[\"test:ui/pop\"]}}".getBytes(StandardCharsets.UTF_8));
        Map<String, byte[]> files = new TreeMap<>();
        List<Issue> issues = new ArrayList<>();

        BedrockSounds.write(PackTree.of(pack), files, issues);

        assertTrue(files.containsKey("sounds/kiln/test/ui/pop.ogg"));
        JsonObject definitions = JsonParser.parseString(new String(files.get("sounds/sound_definitions.json"), StandardCharsets.UTF_8))
            .getAsJsonObject().getAsJsonObject("sound_definitions");
        assertEquals(1, definitions.size());
        JsonObject sound = definitions.getAsJsonObject("test:ui.pop").getAsJsonArray("sounds").get(0).getAsJsonObject();
        assertEquals("sounds/kiln/test/ui/pop", sound.get("name").getAsString());
        assertEquals(0.5, sound.get("volume").getAsDouble());
    }
}
