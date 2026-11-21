package dev.vertcode.kiln.paper;

import org.jspecify.annotations.NullMarked;

/**
 * One menu: the text its Java title contains, and the marker its Bedrock title starts with.
 *
 * @param match the text that finds the menu, usually its background glyph
 * @param marker the colour codes the Bedrock pack looks for
 */
@NullMarked
public record Rule(String match, String marker) {
}
