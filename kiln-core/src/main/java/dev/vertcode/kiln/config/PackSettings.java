package dev.vertcode.kiln.config;

import java.util.regex.Pattern;

import org.jspecify.annotations.NullMarked;

/**
 * Who the pack is: {@code pack:} in {@code kiln.yml}.
 *
 * @param id the pack's id, used in file names and the index ({@code demo})
 * @param name what players read as the pack's name
 * @param description the pack's description, with {@code &} colour codes
 * @param version {@code auto} to number it from git, or a fixed version such as {@code 1.4.0}
 */
@NullMarked
public record PackSettings(String id, String name, String description, String version) {

    /** The version that numbers a pack from the project's git history. */
    public static final String AUTO = "auto";

    private static final Pattern ID = Pattern.compile("[a-z0-9][a-z0-9_-]*");
    private static final String BAD_ID = "pack.id must be lower case letters, digits, - and _ (was %s)";

    /**
     * @param section the {@code pack:} block
     * @return its settings
     */
    public static PackSettings parse(final Section section) {
        String id = section.require("id");
        if (!ID.matcher(id).matches()) {
            throw new KilnConfigException(String.format(BAD_ID, id));
        }

        return new PackSettings(
            id,
            section.string("name", id),
            section.string("description", ""),
            section.string("version", AUTO)
        );
    }
}
