package dev.vertcode.kiln.font;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.jspecify.annotations.NullMarked;

/**
 * Every glyph of the default Java font, menu art included, and the characters space providers use.
 *
 * @param glyphs every bitmap glyph
 * @param spaces every character a space provider moves text with
 */
@NullMarked
public record FontArt(List<Glyph> glyphs, Set<Integer> spaces) {

    /**
     * @param codepoint a character
     * @return the glyph that draws it, if any
     */
    public Optional<Glyph> glyph(final int codepoint) {
        for (Glyph glyph : this.glyphs) {
            if (glyph.codepoint() == codepoint) {
                return Optional.of(glyph);
            }
        }

        return Optional.empty();
    }
}
