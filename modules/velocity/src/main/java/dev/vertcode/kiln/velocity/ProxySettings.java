package dev.vertcode.kiln.velocity;

import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Map;
import java.util.Objects;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.yaml.snakeyaml.Yaml;

/**
 * The plugin's {@code config.yml}. A key missing from the file takes the value in the default file
 * shipped in the jar, so an update that adds a key needs no edit.
 *
 * @param index where the index is, empty for no packs
 * @param timeout how long a read of the index may take
 * @param required whether a player who declines the pack or cannot download it is kicked
 * @param offerDelaySeconds how long after landing on a server the pack is offered
 * @param retrySeconds how long an offer may go unanswered before it is sent again
 * @param retries how often an unanswered offer is sent again
 * @param checkMinutes how often the index is read again, 0 for only on {@code /vkiln reload}
 * @param pushOnChange whether a new build goes to everyone online as soon as it is found
 * @param packCommand whether {@code /pack full} and {@code /pack compat} are registered
 * @param debug whether every offer, removal and answer is logged
 * @param messages the MiniMessage texts under {@code messages:}
 */
@NullMarked
public record ProxySettings(
    String index,
    Duration timeout,
    boolean required,
    long offerDelaySeconds,
    long retrySeconds,
    int retries,
    long checkMinutes,
    boolean pushOnChange,
    boolean packCommand,
    boolean debug,
    Map<String, Object> messages
) {

    private static final String FILE = "config.yml";

    /**
     * Read {@code config.yml} from the data folder, writing the default one first when it is
     * missing.
     *
     * @param folder the plugin's data folder
     * @return the settings
     * @throws IOException when the file cannot be written or read
     */
    public static ProxySettings load(final Path folder) throws IOException {
        Path file = folder.resolve(FILE);
        Map<String, Object> defaults = defaults();
        if (Files.notExists(file)) {
            Files.createDirectories(folder);
            try (InputStream in = Objects.requireNonNull(ProxySettings.class.getResourceAsStream("/" + FILE), FILE)) {
                Files.copy(in, file);
            }
        }

        Map<String, Object> values;
        try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            Map<String, Object> read = new Yaml().load(reader);
            values = read == null ? Map.of() : read;
        }

        Lookup config = new Lookup(values, defaults);
        return new ProxySettings(
            config.text("index").trim(),
            Duration.ofSeconds(Math.max(1, config.number("timeout-seconds"))),
            config.bool("required"),
            Math.max(0, config.number("offer.delay-seconds")),
            Math.max(1, config.number("offer.retry-seconds")),
            (int) Math.max(0, config.number("offer.retries")),
            Math.max(0, config.number("check-minutes")),
            config.bool("push-on-change"),
            config.bool("pack-command"),
            config.bool("debug"),
            config.section("messages")
        );
    }

    /**
     * @param key a key under {@code messages:}, such as {@code choice.usage}
     * @param build the text for a {@code <build>} tag in it
     * @return the message, rendered
     */
    public Component message(final String key, final String build) {
        Object value = Lookup.find(this.messages, key);
        if (value == null) {
            value = Lookup.find(section(defaults(), "messages"), key);
        }

        return MiniMessage.miniMessage().deserialize(value == null ? key : value.toString(), Placeholder.unparsed("build", build));
    }

    /**
     * @param key a key under {@code messages:}
     * @return the message, rendered
     */
    public Component message(final String key) {
        return this.message(key, "");
    }

    /**
     * @param key a key under {@code messages:} that holds a word, not a sentence
     * @return the raw text
     */
    public String word(final String key) {
        Object value = Lookup.find(this.messages, key);
        return value == null ? key : value.toString();
    }

    private static Map<String, Object> defaults() {
        try (InputStream in = Objects.requireNonNull(ProxySettings.class.getResourceAsStream("/" + FILE), FILE)) {
            Map<String, Object> read = new Yaml().load(in);
            return read == null ? Map.of() : read;
        } catch (final IOException exception) {
            throw new IllegalStateException("the default config.yml is missing from the jar", exception);
        }
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> section(final Map<String, Object> map, final String key) {
        Object value = map.get(key);
        return value instanceof Map<?, ?> found ? (Map<String, Object>) found : Map.of();
    }

    /**
     * Looks dotted keys up in the file, then in the defaults.
     */
    private record Lookup(Map<String, Object> values, Map<String, Object> defaults) {

        private Object get(final String key) {
            Object value = find(this.values, key);
            return value != null ? value : Objects.requireNonNull(find(this.defaults, key), key);
        }

        private String text(final String key) {
            return this.get(key).toString();
        }

        private long number(final String key) {
            Object value = this.get(key);
            return value instanceof Number number ? number.longValue() : Long.parseLong(value.toString().trim());
        }

        private boolean bool(final String key) {
            Object value = this.get(key);
            return value instanceof Boolean flag ? flag : Boolean.parseBoolean(value.toString().trim());
        }

        private Map<String, Object> section(final String key) {
            Map<String, Object> found = ProxySettings.section(this.values, key);
            return found.isEmpty() ? ProxySettings.section(this.defaults, key) : found;
        }

        @SuppressWarnings("unchecked")
        private static @Nullable Object find(final Map<String, Object> map, final String key) {
            Object current = map;
            for (String part : key.split("\\.")) {
                if (!(current instanceof Map<?, ?> level)) {
                    return null;
                }

                current = ((Map<String, Object>) level).get(part);
            }

            return current;
        }
    }
}
