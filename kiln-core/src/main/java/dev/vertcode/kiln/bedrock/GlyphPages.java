package dev.vertcode.kiln.bedrock;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import org.jspecify.annotations.NullMarked;

import dev.vertcode.kiln.check.Issue;
import dev.vertcode.kiln.config.BedrockSettings;
import dev.vertcode.kiln.font.Glyph;

/**
 * Turns Java glyphs into Bedrock glyph pages: {@code font/glyph_E5.png} is a 16 by 16 grid holding
 * U+E500 to U+E5FF.
 * <p>
 * How Bedrock draws a page, found by testing in game: a glyph is drawn at the pixel size of its
 * cell, so a page of 64 pixel cells draws its glyphs four times as big as one of 16; its width on
 * the line comes from its opaque pixels, not from the cell. Each page therefore gets the smallest
 * cell that fits its largest glyph at Java's size, and wide art such as a rank tag stays one
 * character, exactly as on Java. Vertically, small cells are drawn from the bottom and large ones
 * around the middle of the line; the two nudges in {@link BedrockSettings} correct what is left.
 */
@NullMarked
public final class GlyphPages {

    /** Pages Bedrock draws its own icons from; a glyph here hides one of Bedrock's. */
    public static final Set<Integer> RESERVED_PAGES = Set.of(0xE0, 0xE1);

    private static final int[] CELLS = {8, 16, 32, 64, 128, 256};
    private static final int BASELINE = 7;

    private GlyphPages() {
    }

    /**
     * @param glyphs the glyphs to place
     * @param settings the Bedrock settings, for the nudges and the largest cell
     * @param issues where to note what was scaled down or lands on a reserved page
     * @return every page by its number, {@code 0xE5}
     */
    public static Map<Integer, BufferedImage> build(final List<Glyph> glyphs, final BedrockSettings settings, final List<Issue> issues) {
        Map<Integer, List<Glyph>> byPage = new TreeMap<>();
        Map<Integer, Glyph> seen = new TreeMap<>();
        for (Glyph glyph : glyphs) {
            Glyph earlier = seen.put(glyph.codepoint(), glyph);
            if (earlier != null) {
                issues.add(Issue.warning(glyph.file(), glyph.label() + " is also drawn by " + earlier.file() + "; this one wins"));
                byPage.get(glyph.page()).remove(earlier);
            }

            byPage.computeIfAbsent(glyph.page(), page -> new ArrayList<>()).add(glyph);
        }

        Map<Integer, BufferedImage> pages = new TreeMap<>();
        for (Map.Entry<Integer, List<Glyph>> entry : byPage.entrySet()) {
            int page = entry.getKey();
            if (RESERVED_PAGES.contains(page)) {
                issues.add(Issue.warning(String.format("glyph_%02X", page), "Bedrock draws its own button and controller icons from this page; glyphs here hide them. Move them to E2 or later"));
            }

            pages.put(page, drawPage(entry.getValue(), settings, issues));
        }

        return pages;
    }

    /**
     * @param glyphs the glyphs on one page
     * @param settings the Bedrock settings
     * @return the cell size, in pixels, that page uses
     */
    public static int cellSize(final List<Glyph> glyphs, final BedrockSettings settings) {
        int need = 0;
        for (Glyph glyph : glyphs) {
            need = Math.max(need, Math.max(glyph.renderWidth(), glyph.height()));
        }

        for (int cell : CELLS) {
            if (cell >= need && cell <= settings.maxCell()) {
                return cell;
            }
        }

        return settings.maxCell();
    }

    private static BufferedImage drawPage(final List<Glyph> glyphs, final BedrockSettings settings, final List<Issue> issues) {
        int cell = cellSize(glyphs, settings);
        BufferedImage sheet = new BufferedImage(cell * 16, cell * 16, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = sheet.createGraphics();
        for (Glyph glyph : glyphs) {
            int width = glyph.renderWidth();
            int height = glyph.height();
            if (Math.max(width, height) > cell) {
                double fit = (double) cell / Math.max(width, height);
                width = Math.max(1, (int) Math.round(width * fit));
                height = Math.max(1, (int) Math.round(height * fit));
                issues.add(Issue.warning(glyph.file(), glyph.label() + " is wider than the largest cell (" + cell + " px), so Bedrock shows it smaller"));
            }

            BufferedImage art = scale(glyph.art(), width, height);
            int index = glyph.codepoint() & 0xFF;
            int x = (index % 16) * cell;
            int y = (index / 16) * cell;
            int offset;
            if (cell <= 16) {
                offset = cell - 1 - glyph.ascent() - (height - glyph.height()) + settings.smallNudge();
            } else {
                offset = (int) Math.round(cell / 2.0 - 4 + (BASELINE - glyph.ascent())) + settings.largeNudge();
            }

            offset = Math.max(0, Math.min(offset, cell - height));
            graphics.drawImage(art, x, y + offset, null);
        }

        graphics.dispose();
        return sheet;
    }

    private static BufferedImage scale(final BufferedImage art, final int width, final int height) {
        if (art.getWidth() == width && art.getHeight() == height) {
            return art;
        }

        BufferedImage scaled = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = scaled.createGraphics();
        boolean shrinking = width < art.getWidth();
        graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, shrinking
            ? RenderingHints.VALUE_INTERPOLATION_BICUBIC
            : RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        graphics.drawImage(art, 0, 0, width, height, null);
        graphics.dispose();
        return scaled;
    }
}
