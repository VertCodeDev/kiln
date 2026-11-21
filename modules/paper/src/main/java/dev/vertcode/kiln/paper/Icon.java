package dev.vertcode.kiln.paper;

import org.jspecify.annotations.NullMarked;

/**
 * One icon of the pack's {@code icons.json}.
 *
 * @param id its name, {@code coin}
 * @param glyph the character the pack draws it with
 * @param bedrock whether the Bedrock pack draws it too
 */
@NullMarked
public record Icon(String id, String glyph, boolean bedrock) {
}
