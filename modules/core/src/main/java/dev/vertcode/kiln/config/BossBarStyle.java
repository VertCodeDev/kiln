package dev.vertcode.kiln.config;

import org.jspecify.annotations.NullMarked;

/**
 * How boss bars whose name contains some text look on Bedrock. Java servers often draw a whole
 * HUD element as a glyph in a boss bar's name and hide the bar with the pack; Bedrock needs the bar
 * hidden by its UI instead.
 *
 * @param match the text the boss bar's name contains, usually a glyph
 * @param hideBar whether the bar under the name is hidden
 * @param hideName whether the name is hidden
 */
@NullMarked
public record BossBarStyle(String match, boolean hideBar, boolean hideName) {
}
