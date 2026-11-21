package dev.vertcode.kiln.config;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.jspecify.annotations.NullMarked;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.SafeConstructor;

/**
 * Everything {@code kiln.yml} says, read once. Paths in it are relative to the folder the file is
 * in, so a project can be built from anywhere.
 *
 * @param root the folder {@code kiln.yml} is in
 * @param pack who the pack is
 * @param sources the folders and zips the pack is made of, in order; a later one wins a path both
 *     have
 * @param generate the commands that write into the sources before a build
 * @param java the Java pack's settings
 * @param bedrock the Bedrock pack's settings
 * @param publish where a publish uploads to, empty when the project does not publish
 * @param items how custom items reach Bedrock
 * @param menus the menus that look on Bedrock the way they do on Java
 * @param hud how the Bedrock HUD is styled
 * @param sounds whether custom sounds are converted for Bedrock
 */
@NullMarked
public record KilnConfig(
    Path root,
    PackSettings pack,
    List<SourceSettings> sources,
    List<GenerateStep> generate,
    JavaSettings java,
    BedrockSettings bedrock,
    Optional<PublishSettings> publish,
    ItemSettings items,
    List<MenuSettings> menus,
    HudSettings hud,
    boolean sounds
) {

    /** The name Kiln looks for in a project's folder. */
    public static final String FILE_NAME = "kiln.yml";

    private static final String NO_FILE = "No %s in %s. Run kiln init to make one.";
    private static final String NOT_A_MAP = "%s must be a block of keys at the top";
    private static final String NO_SOURCES = "sources is empty: name at least one folder with the pack's files";

    /**
     * Read a project's {@code kiln.yml}.
     *
     * @param file the file, or the folder it is in
     * @return what it says
     * @throws IOException when it cannot be read
     */
    public static KilnConfig load(final Path file) throws IOException {
        Path path = Files.isDirectory(file) ? file.resolve(FILE_NAME) : file;
        if (!Files.isRegularFile(path)) {
            throw new KilnConfigException(String.format(NO_FILE, FILE_NAME, path.toAbsolutePath().getParent()));
        }

        Object document;
        try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            document = new Yaml(new SafeConstructor(new LoaderOptions())).load(reader);
        }

        if (!(document instanceof Map<?, ?> map)) {
            throw new KilnConfigException(String.format(NOT_A_MAP, path.getFileName()));
        }

        Map<String, Object> values = new LinkedHashMap<>();
        for (Map.Entry<?, ?> entry : map.entrySet()) {
            values.put(String.valueOf(entry.getKey()), entry.getValue());
        }

        return parse(path.toAbsolutePath().getParent(), new Section("", values));
    }

    /**
     * Build the settings from a block already read.
     *
     * @param root the folder relative paths start from
     * @param section the whole file
     * @return what it says
     */
    public static KilnConfig parse(final Path root, final Section section) {
        PackSettings pack = PackSettings.parse(section.section("pack"));

        List<SourceSettings> sources = new ArrayList<>();
        Section integrations = section.section("integrations");
        SourceSettings.hyperion(root, integrations.section("hyperion")).ifPresent(sources::add);
        for (String source : section.strings("sources")) {
            sources.add(SourceSettings.folder(root, source));
        }

        if (sources.isEmpty()) {
            throw new KilnConfigException(NO_SOURCES);
        }

        List<GenerateStep> generate = new ArrayList<>();
        for (Section step : section.sections("generate")) {
            generate.add(GenerateStep.parse(root, step));
        }

        Optional<PublishSettings> publish = section.has("publish")
            ? Optional.of(PublishSettings.parse(section.section("publish")))
            : Optional.empty();

        return new KilnConfig(
            root,
            pack,
            List.copyOf(sources),
            List.copyOf(generate),
            JavaSettings.parse(section.section("java")),
            BedrockSettings.parse(section.section("bedrock")),
            publish,
            ItemSettings.parse(section.section("bedrock").section("items")),
            List.copyOf(MenuSettings.parse(section.section("menus"))),
            HudSettings.parse(section.section("bedrock").section("hud")),
            section.section("bedrock").bool("sounds", true)
        );
    }

    /**
     * @return the folder build output goes to
     */
    public Path buildFolder() {
        return this.root.resolve("build").resolve("kiln");
    }
}
