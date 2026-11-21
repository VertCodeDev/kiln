package dev.vertcode.kiln.font;

import java.awt.image.BufferedImage;

import org.jspecify.annotations.NullMarked;

/**
 * One character a Java bitmap font draws.
 *
 * @param codepoint the character
 * @param art its picture, cropped to its cell with empty columns at the sides removed
 * @param height how tall Java draws it, in text pixels
 * @param ascent how far above the baseline its top is, in text pixels
 * @param file the font texture it came from, {@code demo:font/ranks/star.png}
 */
@NullMarked
public record Glyph(int codepoint, BufferedImage art, int height, int ascent, String file) {

    /**
     * @return the Bedrock glyph page it lands on, {@code 0xE5} for U+E520
     */
    public int page() {
        return this.codepoint >> 8;
    }

    /**
     * @return the width Java draws it at, in text pixels
     */
    public int renderWidth() {
        return Math.max(1, (int) Math.ceil(this.art.getWidth() * (double) this.height / this.art.getHeight()));
    }

    /**
     * @return the character as {@code U+E520}
     */
    public String label() {
        return String.format("U+%04X", this.codepoint);
    }
}
