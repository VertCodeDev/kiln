package dev.vertcode.kiln.config;

import java.util.List;

import org.jspecify.annotations.NullMarked;

/**
 * The Bedrock pack's settings: {@code bedrock:} in {@code kiln.yml}.
 *
 * @param enabled whether a build makes a Bedrock pack at all
 * @param minEngineVersion the oldest Bedrock version the pack is for, as three numbers
 * @param smallNudge how many pixels to move a glyph down in a page of 16 pixel cells or smaller
 *     (negative moves it up); tuned in game, changed only when a Bedrock update moves icons
 * @param largeNudge the same for pages of larger cells, which hold wide art such as rank tags
 * @param maxCell the largest cell a glyph page may use, in pixels
 */
@NullMarked
public record BedrockSettings(boolean enabled, List<Integer> minEngineVersion, int smallNudge, int largeNudge, int maxCell) {

    private static final String BAD_ENGINE = "bedrock.min-engine-version must be three numbers, such as [1, 21, 80]";

    /**
     * @param section the {@code bedrock:} block
     * @return its settings
     */
    public static BedrockSettings parse(final Section section) {
        List<String> engine = section.strings("min-engine-version");
        List<Integer> version;
        if (engine.isEmpty()) {
            version = List.of(1, 21, 80);
        } else {
            if (engine.size() != 3) {
                throw new KilnConfigException(BAD_ENGINE);
            }

            try {
                version = List.of(Integer.parseInt(engine.get(0)), Integer.parseInt(engine.get(1)), Integer.parseInt(engine.get(2)));
            } catch (final NumberFormatException exception) {
                throw new KilnConfigException(BAD_ENGINE);
            }
        }

        Section glyphs = section.section("glyphs");
        return new BedrockSettings(
            section.bool("enabled", true),
            version,
            glyphs.integer("small-nudge", -3),
            glyphs.integer("large-nudge", 1),
            glyphs.integer("max-cell", 128)
        );
    }
}
