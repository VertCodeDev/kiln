package dev.vertcode.kiln.config;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/**
 * One block of {@code kiln.yml} with typed reads. Every read names its full path in the error, so
 * a typo in the file says where it is ({@code bedrock.glyphs.max-cell must be a number}).
 */
@NullMarked
public final class Section {

    private static final String WRONG_TYPE = "%s must be %s";
    private static final String MISSING = "%s is missing";

    private final String path;
    private final Map<String, Object> values;

    /**
     * @param path where this block sits in the file, empty for the root
     * @param values the block's keys and values as YAML read them
     */
    public Section(final String path, final Map<String, Object> values) {
        this.path = path;
        this.values = values;
    }

    /**
     * @param path where the block would sit in the file
     * @return an empty block, for one the file leaves out
     */
    public static Section empty(final String path) {
        return new Section(path, Map.of());
    }

    /**
     * @return where this block sits in the file
     */
    public String path() {
        return this.path;
    }

    /**
     * @param key a key
     * @return whether the block has it
     */
    public boolean has(final String key) {
        return this.values.containsKey(key);
    }

    /**
     * @return every key and value of the block, in file order
     */
    public Map<String, Object> raw() {
        return new LinkedHashMap<>(this.values);
    }

    /**
     * @param key a key
     * @return the block under it, empty when the file leaves it out
     */
    public Section section(final String key) {
        Object value = this.values.get(key);
        if (value == null) {
            return empty(this.child(key));
        }

        if (!(value instanceof Map<?, ?> map)) {
            throw new KilnConfigException(String.format(WRONG_TYPE, this.child(key), "a block of keys"));
        }

        Map<String, Object> copy = new LinkedHashMap<>();
        for (Map.Entry<?, ?> entry : map.entrySet()) {
            copy.put(String.valueOf(entry.getKey()), entry.getValue());
        }

        return new Section(this.child(key), copy);
    }

    /**
     * @param key a key
     * @return its text, or empty when the file leaves it out
     */
    public Optional<String> string(final String key) {
        Object value = this.values.get(key);
        if (value == null) {
            return Optional.empty();
        }

        if (value instanceof Map<?, ?> || value instanceof List<?>) {
            throw new KilnConfigException(String.format(WRONG_TYPE, this.child(key), "text"));
        }

        return Optional.of(String.valueOf(value));
    }

    /**
     * @param key a key
     * @param fallback what to use when the file leaves it out
     * @return its text
     */
    public String string(final String key, final String fallback) {
        return this.string(key).orElse(fallback);
    }

    /**
     * @param key a key the file must have
     * @return its text
     */
    public String require(final String key) {
        return this.string(key).orElseThrow(() -> new KilnConfigException(String.format(MISSING, this.child(key))));
    }

    /**
     * @param key a key
     * @param fallback what to use when the file leaves it out
     * @return its whole number
     */
    public int integer(final String key, final int fallback) {
        Object value = this.values.get(key);
        if (value == null) {
            return fallback;
        }

        if (!(value instanceof Number number)) {
            throw new KilnConfigException(String.format(WRONG_TYPE, this.child(key), "a number"));
        }

        return number.intValue();
    }

    /**
     * @param key a key
     * @param fallback what to use when the file leaves it out
     * @return its yes or no
     */
    public boolean bool(final String key, final boolean fallback) {
        Object value = this.values.get(key);
        if (value == null) {
            return fallback;
        }

        if (!(value instanceof Boolean flag)) {
            throw new KilnConfigException(String.format(WRONG_TYPE, this.child(key), "true or false"));
        }

        return flag;
    }

    /**
     * @param key a key
     * @return its list of texts, empty when the file leaves it out; a single text counts as a list
     *     of one
     */
    public List<String> strings(final String key) {
        Object value = this.values.get(key);
        if (value == null) {
            return List.of();
        }

        if (!(value instanceof List<?> list)) {
            return List.of(String.valueOf(value));
        }

        List<String> texts = new ArrayList<>();
        for (Object item : list) {
            texts.add(String.valueOf(item));
        }

        return texts;
    }

    /**
     * @param key a key
     * @return its list of blocks, empty when the file leaves it out
     */
    public List<Section> sections(final String key) {
        Object value = this.values.get(key);
        if (value == null) {
            return List.of();
        }

        if (!(value instanceof List<?> list)) {
            throw new KilnConfigException(String.format(WRONG_TYPE, this.child(key), "a list"));
        }

        List<Section> blocks = new ArrayList<>();
        for (int i = 0; i < list.size(); i++) {
            Object item = list.get(i);
            String where = this.child(key) + "[" + i + "]";
            if (item instanceof Map<?, ?> map) {
                Map<String, Object> copy = new LinkedHashMap<>();
                for (Map.Entry<?, ?> entry : map.entrySet()) {
                    copy.put(String.valueOf(entry.getKey()), entry.getValue());
                }

                blocks.add(new Section(where, copy));
            } else {
                throw new KilnConfigException(String.format(WRONG_TYPE, where, "a block of keys"));
            }
        }

        return blocks;
    }

    /**
     * @param key a key
     * @return the value as YAML read it, or {@code null}
     */
    public @Nullable Object get(final String key) {
        return this.values.get(key);
    }

    private String child(final String key) {
        return this.path.isEmpty() ? key : this.path + "." + key;
    }
}
