package dev.vertcode.kiln.check;

import org.jspecify.annotations.NullMarked;

/**
 * How bad an {@link Issue} is.
 */
@NullMarked
public enum Level {

    /** Fine, but worth knowing: a glyph that only works on Java, a skipped optional source. */
    NOTE,

    /** Probably a mistake, but the pack still works. */
    WARNING,

    /** The pack is broken; a publish refuses to upload it. */
    ERROR
}
