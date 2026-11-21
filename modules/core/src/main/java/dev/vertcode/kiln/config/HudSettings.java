package dev.vertcode.kiln.config;

import java.util.ArrayList;
import java.util.List;

import org.jspecify.annotations.NullMarked;

/**
 * How the Bedrock HUD is styled: {@code bedrock.hud:} in {@code kiln.yml}.
 * <pre>
 * bedrock:
 *   hud:
 *     hide-sidebar-numbers: true       # Geyser shows the red numbers even when Java hides them
 *     bossbars:
 *       - match: ""              # a boss bar whose name contains this
 *         hide-bar: true               # shows its name (a glyph) without the bar under it
 * </pre>
 *
 * @param hideSidebarNumbers whether the sidebar's score numbers are hidden on Bedrock
 * @param bossBars the boss bars styled by what their name contains
 */
@NullMarked
public record HudSettings(boolean hideSidebarNumbers, List<BossBarStyle> bossBars) {

    /**
     * @param section the {@code bedrock.hud:} block
     * @return its settings
     */
    public static HudSettings parse(final Section section) {
        List<BossBarStyle> bossBars = new ArrayList<>();
        for (Section bar : section.sections("bossbars")) {
            bossBars.add(new BossBarStyle(bar.require("match"), bar.bool("hide-bar", true), bar.bool("hide-name", false)));
        }

        return new HudSettings(section.bool("hide-sidebar-numbers", false), List.copyOf(bossBars));
    }

    /**
     * @return whether anything is styled at all
     */
    public boolean styled() {
        return this.hideSidebarNumbers || !this.bossBars.isEmpty();
    }
}
