package dev.vertcode.kiln.bedrock;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import dev.vertcode.kiln.check.Issue;
import dev.vertcode.kiln.check.Level;
import dev.vertcode.kiln.config.BedrockSettings;
import dev.vertcode.kiln.font.Glyph;

class GlyphPagesTest {

    private static final BedrockSettings SETTINGS = new BedrockSettings(true, List.of(1, 21, 80), -3, 1, 128);

    @Test
    void aWideTagGetsACellWideEnoughToStayOneCharacter() {
        Glyph tag = glyph(0xE520, 45, 9, 8);
        assertEquals(64, GlyphPages.cellSize(List.of(tag), SETTINGS));

        Map<Integer, BufferedImage> pages = GlyphPages.build(List.of(tag), SETTINGS, new ArrayList<>());
        assertEquals(64 * 16, pages.get(0xE5).getWidth());
    }

    @Test
    void anIconPageUsesSmallCellsAndTheTagIsDrawnInItsOwnCell() {
        Glyph icon = glyph(0xEA05, 8, 8, 7);
        Map<Integer, BufferedImage> pages = GlyphPages.build(List.of(icon), SETTINGS, new ArrayList<>());
        BufferedImage page = pages.get(0xEA);
        assertEquals(8 * 16, page.getWidth());

        int cellX = (5 % 16) * 8;
        boolean drawn = false;
        for (int x = cellX; x < cellX + 8; x++) {
            for (int y = 0; y < 8; y++) {
                drawn |= (page.getRGB(x, y) >>> 24) != 0;
            }
        }

        assertTrue(drawn);
    }

    @Test
    void aGlyphOnBedrocksOwnPageIsAWarning() {
        List<Issue> issues = new ArrayList<>();
        GlyphPages.build(List.of(glyph(0xE105, 8, 8, 7)), SETTINGS, issues);
        assertTrue(issues.stream().anyMatch(issue -> issue.level() == Level.WARNING && issue.where().equals("glyph_E1")));
    }

    private static Glyph glyph(final int codepoint, final int width, final int height, final int ascent) {
        BufferedImage art = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        for (int x = 0; x < width; x++) {
            for (int y = 0; y < height; y++) {
                art.setRGB(x, y, 0xFFFF5C8A);
            }
        }

        return new Glyph(codepoint, art, height, ascent, "test:font/glyph.png");
    }
}
