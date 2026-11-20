package dev.vertcode.kiln.config;

import java.util.Optional;

import org.jspecify.annotations.NullMarked;

/**
 * The Java pack's settings: {@code java:} in {@code kiln.yml}. A source with its own
 * {@code pack.mcmeta} keeps it, with {@code {{VERSION}}} filled in; these are only used to write one
 * when no source has it.
 *
 * @param packFormat the pack format, or empty to require a {@code pack.mcmeta} in the sources
 * @param minFormat the oldest format the pack says it supports
 * @param maxFormat the newest format the pack says it supports
 */
@NullMarked
public record JavaSettings(Optional<Integer> packFormat, int minFormat, int maxFormat) {

    /**
     * @param section the {@code java:} block
     * @return its settings
     */
    public static JavaSettings parse(final Section section) {
        Optional<Integer> format = section.has("pack-format") ? Optional.of(section.integer("pack-format", 0)) : Optional.empty();
        int min = section.integer("min-format", format.orElse(0));
        int max = section.integer("max-format", format.orElse(0));
        return new JavaSettings(format, min, max);
    }
}
