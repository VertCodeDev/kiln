package dev.vertcode.kiln.bedrock;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.UUID;

import javax.imageio.ImageIO;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import org.jspecify.annotations.NullMarked;

import dev.vertcode.kiln.check.Issue;
import dev.vertcode.kiln.config.BedrockSettings;
import dev.vertcode.kiln.config.PackSettings;
import dev.vertcode.kiln.font.Glyph;
import dev.vertcode.kiln.font.JavaFonts;
import dev.vertcode.kiln.pack.PackTree;
import dev.vertcode.kiln.pack.PackVersion;

/**
 * Lays out the Bedrock pack's files from the merged Java sources: the manifest, the icon and the
 * glyph pages. Items, sounds and menus come in later steps; each one adds its files here.
 * <p>
 * The pack's ids are worked out from the pack's id, so every build of the same pack has the same
 * ids and Bedrock treats a new build as an update, not as a second pack.
 */
@NullMarked
public final class BedrockPackBuilder {

    /** The Bedrock pack's manifest. */
    public static final String MANIFEST = "manifest.json";

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    private BedrockPackBuilder() {
    }

    /**
     * @param tree the merged sources
     * @param pack the pack's settings
     * @param settings the Bedrock settings
     * @param version the build's version
     * @param issues where to note what could not be converted
     * @return the Bedrock pack's files by path
     */
    public static Map<String, byte[]> files(final PackTree tree, final PackSettings pack, final BedrockSettings settings, final PackVersion version, final List<Issue> issues) {
        Map<String, byte[]> files = new TreeMap<>();
        files.put(MANIFEST, (GSON.toJson(manifest(pack, settings, version)) + "\n").getBytes(StandardCharsets.UTF_8));

        Optional<byte[]> icon = tree.file("pack.png");
        icon.ifPresent(bytes -> files.put("pack_icon.png", bytes));

        List<Glyph> glyphs = JavaFonts.read(tree, issues);
        Map<Integer, BufferedImage> pages = GlyphPages.build(glyphs, settings, issues);
        for (Map.Entry<Integer, BufferedImage> page : pages.entrySet()) {
            files.put(String.format("font/glyph_%02X.png", page.getKey()), png(page.getValue()));
        }

        return files;
    }

    /**
     * @param pack the pack's settings
     * @return the id Bedrock knows the pack by, the same for every build of it
     */
    public static UUID headerId(final PackSettings pack) {
        return UUID.nameUUIDFromBytes(("kiln:" + pack.id() + ":header").getBytes(StandardCharsets.UTF_8));
    }

    private static JsonObject manifest(final PackSettings pack, final BedrockSettings settings, final PackVersion version) {
        JsonObject header = new JsonObject();
        header.addProperty("name", pack.name());
        header.addProperty("description", pack.description().replaceAll("&(#[0-9A-Fa-f]{6}|[0-9a-fk-or])", ""));
        header.addProperty("uuid", headerId(pack).toString());
        header.add("version", numbers(version.numbers()));
        header.add("min_engine_version", numbers(settings.minEngineVersion()));

        JsonObject module = new JsonObject();
        module.addProperty("type", "resources");
        module.addProperty("uuid", UUID.nameUUIDFromBytes(("kiln:" + pack.id() + ":resources").getBytes(StandardCharsets.UTF_8)).toString());
        module.add("version", numbers(version.numbers()));
        JsonArray modules = new JsonArray();
        modules.add(module);

        JsonObject manifest = new JsonObject();
        manifest.addProperty("format_version", 2);
        manifest.add("header", header);
        manifest.add("modules", modules);
        return manifest;
    }

    private static JsonArray numbers(final List<Integer> values) {
        JsonArray array = new JsonArray();
        for (int value : values) {
            array.add(value);
        }

        return array;
    }

    private static byte[] png(final BufferedImage image) {
        try {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            ImageIO.write(image, "png", bytes);
            return bytes.toByteArray();
        } catch (final IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }
}
