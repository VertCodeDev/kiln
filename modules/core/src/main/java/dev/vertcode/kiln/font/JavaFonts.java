package dev.vertcode.kiln.font;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import javax.imageio.ImageIO;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.jspecify.annotations.NullMarked;

import dev.vertcode.kiln.check.Issue;
import dev.vertcode.kiln.pack.PackTree;

/**
 * Reads the glyphs of the default Java font, the only font Bedrock has: every bitmap provider in
 * {@code assets/minecraft/font/default.json}, following {@code reference} providers into the fonts
 * they name. Space providers and art too tall for a line of text are Java only; they are noted, not
 * converted.
 */
@NullMarked
public final class JavaFonts {

    /** The font file Bedrock's text comes from. */
    public static final String DEFAULT_FONT = "assets/minecraft/font/default.json";

    /** Taller than this and a glyph is menu or logo art that a line of Bedrock text cannot hold. */
    public static final int TEXT_HEIGHT_LIMIT = 20;

    private JavaFonts() {
    }

    /**
     * @param tree the merged pack
     * @param issues where to note what could not be read or converted
     * @return every glyph Bedrock can draw, in file order
     */
    public static List<Glyph> read(final PackTree tree, final List<Issue> issues) {
        List<Glyph> glyphs = new ArrayList<>();
        if (!tree.has(DEFAULT_FONT)) {
            return glyphs;
        }

        readFont(tree, DEFAULT_FONT, glyphs, issues, new HashSet<>(), false, new HashSet<>());
        return glyphs;
    }

    /**
     * Read every glyph of the default font, menu art included, and every character a space
     * provider moves the text with. Menus use this: a Java menu title is a background glyph pushed
     * into place with space characters, and Bedrock needs the glyph's art and the characters to
     * take out of the title.
     *
     * @param tree the merged pack
     * @return every glyph and every space character
     */
    public static FontArt art(final PackTree tree) {
        List<Glyph> glyphs = new ArrayList<>();
        Set<Integer> spaces = new HashSet<>();
        if (tree.has(DEFAULT_FONT)) {
            readFont(tree, DEFAULT_FONT, glyphs, new ArrayList<>(), new HashSet<>(), true, spaces);
        }

        return new FontArt(glyphs, spaces);
    }

    private static void readFont(
        final PackTree tree,
        final String path,
        final List<Glyph> glyphs,
        final List<Issue> issues,
        final Set<String> seen,
        final boolean everything,
        final Set<Integer> spaces
    ) {
        if (!seen.add(path)) {
            return;
        }

        Optional<byte[]> bytes = tree.file(path);
        if (bytes.isEmpty()) {
            issues.add(Issue.error(path, "the font is referenced but not in the pack"));
            return;
        }

        JsonObject font;
        try {
            font = JsonParser.parseString(new String(bytes.get(), StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (final RuntimeException exception) {
            issues.add(Issue.error(path, "is not valid JSON: " + exception.getMessage()));
            return;
        }

        JsonArray providers = font.has("providers") ? font.getAsJsonArray("providers") : new JsonArray();
        for (JsonElement element : providers) {
            JsonObject provider = element.getAsJsonObject();
            String type = provider.has("type") ? provider.get("type").getAsString() : "";
            switch (type) {
                case "bitmap" -> readBitmap(tree, path, provider, glyphs, issues, everything);
                case "reference" -> readFont(tree, fontPath(provider.get("id").getAsString()), glyphs, issues, seen, everything, spaces);
                case "space" -> {
                    if (provider.has("advances")) {
                        for (String character : provider.getAsJsonObject("advances").keySet()) {
                            character.codePoints().forEach(spaces::add);
                        }
                    }

                    issues.add(Issue.note(path, "a space provider only works on Java; Bedrock has no shifting characters"));
                }
                default -> issues.add(Issue.note(path, "a " + type + " provider only works on Java"));
            }
        }
    }

    private static void readBitmap(
        final PackTree tree,
        final String fontPath,
        final JsonObject provider,
        final List<Glyph> glyphs,
        final List<Issue> issues,
        final boolean everything
    ) {
        String file = provider.get("file").getAsString();
        int height = provider.has("height") ? provider.get("height").getAsInt() : 8;
        int ascent = provider.has("ascent") ? provider.get("ascent").getAsInt() : 7;
        List<int[]> rows = rows(provider.getAsJsonArray("chars"));
        if (!everything && (height > TEXT_HEIGHT_LIMIT || ascent > height || ascent < -100)) {
            issues.add(Issue.note(file, "is " + height + " pixels tall with ascent " + ascent + ", menu art that stays Java only"));
            return;
        }

        String texture = texturePath(file);
        Optional<byte[]> bytes = tree.file(texture);
        if (bytes.isEmpty()) {
            issues.add(Issue.error(fontPath, "names " + file + ", but " + texture + " is not in the pack"));
            return;
        }

        BufferedImage image;
        try {
            image = ImageIO.read(new ByteArrayInputStream(bytes.get()));
        } catch (final IOException exception) {
            image = null;
        }

        if (image == null || rows.isEmpty()) {
            issues.add(Issue.error(texture, "is not a picture Kiln can read"));
            return;
        }

        int columns = 0;
        for (int[] row : rows) {
            columns = Math.max(columns, row.length);
        }

        int cellWidth = image.getWidth() / columns;
        int cellHeight = image.getHeight() / rows.size();
        for (int r = 0; r < rows.size(); r++) {
            int[] row = rows.get(r);
            for (int c = 0; c < row.length; c++) {
                int codepoint = row[c];
                if (codepoint == ' ' || codepoint == 0) {
                    continue;
                }

                BufferedImage cell = image.getSubimage(c * cellWidth, r * cellHeight, cellWidth, cellHeight);
                Optional<BufferedImage> trimmed = trimColumns(cell);
                if (trimmed.isEmpty()) {
                    issues.add(Issue.note(file, String.format("U+%04X is empty", codepoint)));
                    continue;
                }

                glyphs.add(new Glyph(codepoint, trimmed.get(), height, ascent, file));
            }
        }
    }

    private static List<int[]> rows(final JsonArray chars) {
        List<int[]> rows = new ArrayList<>();
        for (JsonElement row : chars) {
            rows.add(row.getAsString().codePoints().toArray());
        }

        return rows;
    }

    private static Optional<BufferedImage> trimColumns(final BufferedImage cell) {
        int left = -1;
        int right = -1;
        for (int x = 0; x < cell.getWidth(); x++) {
            for (int y = 0; y < cell.getHeight(); y++) {
                if ((cell.getRGB(x, y) >>> 24) != 0) {
                    if (left < 0) {
                        left = x;
                    }

                    right = x;
                    break;
                }
            }
        }

        if (left < 0) {
            return Optional.empty();
        }

        BufferedImage copy = new BufferedImage(right - left + 1, cell.getHeight(), BufferedImage.TYPE_INT_ARGB);
        copy.getGraphics().drawImage(cell.getSubimage(left, 0, right - left + 1, cell.getHeight()), 0, 0, null);
        return Optional.of(copy);
    }

    /**
     * @param id a resource id such as {@code demo:font/ranks/star.png}
     * @return its path in the pack, {@code assets/demo/textures/font/ranks/star.png}
     */
    public static String texturePath(final String id) {
        String namespace = id.contains(":") ? id.substring(0, id.indexOf(':')) : "minecraft";
        String path = id.contains(":") ? id.substring(id.indexOf(':') + 1) : id;
        return "assets/" + namespace + "/textures/" + path;
    }

    private static String fontPath(final String id) {
        String namespace = id.contains(":") ? id.substring(0, id.indexOf(':')) : "minecraft";
        String path = id.contains(":") ? id.substring(id.indexOf(':') + 1) : id;
        return "assets/" + namespace + "/font/" + path + ".json";
    }
}
