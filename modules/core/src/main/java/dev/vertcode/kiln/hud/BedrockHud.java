package dev.vertcode.kiln.hud;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import org.jspecify.annotations.NullMarked;

import dev.vertcode.kiln.config.BossBarStyle;
import dev.vertcode.kiln.config.HudSettings;

/**
 * Styles the Bedrock HUD with JSON UI, for what Geyser cannot carry over:
 * <ul>
 * <li>the sidebar's score numbers, which Geyser shows even when Java hides them;</li>
 * <li>boss bars whose name is a glyph, whose bar Java servers hide with the pack.</li>
 * </ul>
 * Boss bars are matched on the text in their name, which Geyser passes to Bedrock as it is, so no
 * server plugin is needed. Every change adds to the vanilla controls instead of replacing them, and
 * none touches the keys Geyser's own pack changes.
 */
@NullMarked
public final class BedrockHud {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    private BedrockHud() {
    }

    /**
     * @param settings the HUD settings
     * @param files the Bedrock pack's files, which this adds to
     */
    public static void write(final HudSettings settings, final Map<String, byte[]> files) {
        if (settings.hideSidebarNumbers()) {
            JsonObject hidden = new JsonObject();
            hidden.addProperty("visible", false);
            JsonObject scoreboards = new JsonObject();
            scoreboards.addProperty("namespace", "scoreboard");
            scoreboards.add("scoreboard_sidebar_score", hidden);
            files.put("ui/scoreboards.json", json(scoreboards));
        }

        List<String> barMatches = new ArrayList<>();
        List<String> nameMatches = new ArrayList<>();
        for (BossBarStyle style : settings.bossBars()) {
            if (style.hideBar()) {
                barMatches.add(style.match());
            }

            if (style.hideName()) {
                nameMatches.add(style.match());
            }
        }

        if (barMatches.isEmpty() && nameMatches.isEmpty()) {
            return;
        }

        JsonObject hud = new JsonObject();
        hud.addProperty("namespace", "hud");
        if (!barMatches.isEmpty()) {
            hud.add("boss_health_panel/progress_bar_for_collections", hiddenWhen(barMatches));
        }

        if (!nameMatches.isEmpty()) {
            hud.add("boss_name_panel/boss_name", hiddenWhen(nameMatches));
        }

        files.put("ui/hud_screen.json", json(hud));
    }

    /**
     * @param matches texts a boss bar's name may contain
     * @return a change that hides the control while the name contains any of them
     */
    private static JsonObject hiddenWhen(final List<String> matches) {
        StringBuilder expression = new StringBuilder();
        for (String match : matches) {
            if (!expression.isEmpty()) {
                expression.append(" and ");
            }

            expression.append("((#bossName - '").append(match.replace("'", "")).append("') = #bossName)");
        }

        JsonObject name = new JsonObject();
        name.addProperty("binding_type", "collection");
        name.addProperty("binding_collection_name", "boss_bars");
        name.addProperty("binding_name", "#bossName");
        JsonObject visible = new JsonObject();
        visible.addProperty("binding_type", "view");
        visible.addProperty("source_property_name", "(" + expression + ")");
        visible.addProperty("target_property_name", "#visible");
        JsonArray bindings = new JsonArray();
        bindings.add(name);
        bindings.add(visible);

        JsonObject modification = new JsonObject();
        modification.addProperty("array_name", "bindings");
        modification.addProperty("operation", "insert_back");
        modification.add("value", bindings);
        JsonArray modifications = new JsonArray();
        modifications.add(modification);
        JsonObject change = new JsonObject();
        change.add("modifications", modifications);
        return change;
    }

    private static byte[] json(final JsonObject object) {
        return (GSON.toJson(object) + "\n").getBytes(StandardCharsets.UTF_8);
    }
}
