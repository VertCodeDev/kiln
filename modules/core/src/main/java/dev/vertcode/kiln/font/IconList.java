package dev.vertcode.kiln.font;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import dev.vertcode.kiln.check.Issue;
import dev.vertcode.kiln.pack.PackTree;
import org.jspecify.annotations.NullMarked;

/**
 * The {@code icons.json} Kiln's Paper plugin reads for {@code %kiln_icon_<id>%}: every bitmap glyph
 * of the default font by name, and whether Bedrock draws it too.
 *
 * <p>A glyph is named after its texture: {@code demo:font/icons/coin.png} is {@code coin}. A
 * texture that holds several glyphs names them {@code <name>_1}, {@code <name>_2} and so on, in the
 * order its {@code chars} list them. When two textures share a name the first one keeps it.
 *
 * <pre>{@code
 * { "icons": { "coin": { "glyph": "", "codepoint": "U+EA01", "bedrock": true } } }
 * }</pre>
 */
@NullMarked
public final class IconList {

    private IconList() {
    }

    /**
     * @param tree the merged pack
     * @param bedrock whether the build makes a Bedrock pack, whose glyph pages draw the icons
     * @param issues where a name two textures share is noted
     * @return the file's bytes, or empty when the font has no bitmap glyphs
     */
    public static Optional<byte[]> build(final PackTree tree, final boolean bedrock, final List<Issue> issues) {
        List<Glyph> glyphs = JavaFonts.art(tree).glyphs();
        if (glyphs.isEmpty()) {
            return Optional.empty();
        }

        // What Bedrock draws: the glyphs that fit a line of text; menu art and banners stay Java only.
        Set<Integer> onBedrock = new HashSet<>();
        if (bedrock) {
            for (Glyph glyph : JavaFonts.read(tree, new ArrayList<>())) {
                onBedrock.add(glyph.codepoint());
            }
        }

        Map<String, Integer> perFile = new HashMap<>();
        for (Glyph glyph : glyphs) {
            perFile.merge(glyph.file(), 1, Integer::sum);
        }

        Map<String, Integer> seen = new HashMap<>();
        Map<String, String> owner = new HashMap<>();
        TreeMap<String, JsonObject> icons = new TreeMap<>();
        for (Glyph glyph : glyphs) {
            String base = name(glyph.file());
            String id = base;
            if (perFile.get(glyph.file()) > 1) {
                id = base + "_" + seen.merge(glyph.file(), 1, Integer::sum);
            }

            String first = owner.putIfAbsent(id, glyph.file());
            if (first != null) {
                if (!first.equals(glyph.file())) {
                    issues.add(Issue.note(glyph.file(), "is icon " + id + " too, which " + first + " already is; %kiln_icon_" + id + "% stays the first"));
                }

                continue;
            }

            JsonObject icon = new JsonObject();
            icon.addProperty("glyph", new String(Character.toChars(glyph.codepoint())));
            icon.addProperty("codepoint", glyph.label());
            icon.addProperty("bedrock", onBedrock.contains(glyph.codepoint()));
            icons.put(id, icon);
        }

        JsonObject list = new JsonObject();
        JsonObject named = new JsonObject();
        icons.forEach(named::add);
        list.add("icons", named);
        return Optional.of(new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create().toJson(list).getBytes(StandardCharsets.UTF_8));
    }

    /**
     * @param file a texture id such as {@code demo:font/icons/coin.png}
     * @return its name, {@code coin}
     */
    static String name(final String file) {
        String path = file.substring(file.indexOf(':') + 1);
        String last = path.substring(path.lastIndexOf('/') + 1);
        if (last.endsWith(".png")) {
            last = last.substring(0, last.length() - 4);
        }

        return last.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_]", "_");
    }
}
