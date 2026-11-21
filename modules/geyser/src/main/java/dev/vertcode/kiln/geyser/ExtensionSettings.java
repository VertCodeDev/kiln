package dev.vertcode.kiln.geyser;

import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

import org.jspecify.annotations.NullMarked;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.SafeConstructor;

/**
 * What the extension's {@code config.yml} says.
 *
 * @param index where the index is: a URL or a file path, empty when it is not set yet
 * @param packs the pack ids to load, empty for every pack with a Bedrock pack
 * @param priority the priority asked for, or empty for {@code auto}
 * @param timeout how long to wait for each download
 */
@NullMarked
public record ExtensionSettings(String index, List<String> packs, Optional<String> priority, Duration timeout) {

    /** The config file's name in the extension's folder. */
    public static final String FILE_NAME = "config.yml";

    /**
     * Read the config, writing the default one first when there is none.
     *
     * @param folder the extension's data folder
     * @return the settings
     * @throws IOException when the file cannot be read or written
     */
    public static ExtensionSettings load(final Path folder) throws IOException {
        Path file = folder.resolve(FILE_NAME);
        if (!Files.exists(file)) {
            Files.createDirectories(folder);
            try (InputStream bundled = ExtensionSettings.class.getResourceAsStream("/" + FILE_NAME)) {
                if (bundled == null) {
                    throw new IOException("the bundled config.yml is missing from the jar");
                }

                Files.copy(bundled, file);
            }
        }

        Object document;
        try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            document = new Yaml(new SafeConstructor(new LoaderOptions())).load(reader);
        }

        Map<?, ?> values = document instanceof Map<?, ?> map ? map : Map.of();
        String index = String.valueOf(values.get("index") == null ? "" : values.get("index")).trim();
        List<String> packs = new ArrayList<>();
        if (values.get("packs") instanceof List<?> list) {
            for (Object pack : list) {
                packs.add(String.valueOf(pack));
            }
        }

        String priority = String.valueOf(values.get("priority") == null ? "auto" : values.get("priority")).toLowerCase(Locale.ROOT);
        int seconds = values.get("timeout-seconds") instanceof Number number ? number.intValue() : 15;
        return new ExtensionSettings(index, List.copyOf(packs), "auto".equals(priority) ? Optional.empty() : Optional.of(priority), Duration.ofSeconds(seconds));
    }
}
