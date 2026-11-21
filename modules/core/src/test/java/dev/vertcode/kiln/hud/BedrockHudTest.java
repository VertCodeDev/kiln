package dev.vertcode.kiln.hud;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import org.junit.jupiter.api.Test;

import dev.vertcode.kiln.config.BossBarStyle;
import dev.vertcode.kiln.config.HudSettings;

class BedrockHudTest {

    @Test
    void hidesTheSidebarNumbersAndTheBarOfAGlyphBossBar() {
        Map<String, byte[]> files = new TreeMap<>();
        BedrockHud.write(new HudSettings(true, List.of(new BossBarStyle("", true, false))), files);

        assertTrue(new String(files.get("ui/scoreboards.json"), StandardCharsets.UTF_8).contains("scoreboard_sidebar_score"));
        String hud = new String(files.get("ui/hud_screen.json"), StandardCharsets.UTF_8);
        assertTrue(hud.contains("boss_health_panel/progress_bar_for_collections"));
        assertTrue(hud.contains(""));
        assertFalse(hud.contains("boss_name_panel/boss_name"));
    }

    @Test
    void writesNothingWhenNothingIsStyled() {
        Map<String, byte[]> files = new TreeMap<>();
        BedrockHud.write(new HudSettings(false, List.of()), files);
        assertTrue(files.isEmpty());
    }
}
