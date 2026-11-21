package dev.vertcode.kiln.check;

import org.jspecify.annotations.NullMarked;

/**
 * Something a build or a check found: an error stops a publish, a warning does not.
 *
 * @param level how bad it is
 * @param where the file or setting it is about
 * @param message what is wrong, in plain words
 */
@NullMarked
public record Issue(Level level, String where, String message) {

    /**
     * @param where the file or setting
     * @param message what is wrong
     * @return an error
     */
    public static Issue error(final String where, final String message) {
        return new Issue(Level.ERROR, where, message);
    }

    /**
     * @param where the file or setting
     * @param message what is wrong
     * @return a warning
     */
    public static Issue warning(final String where, final String message) {
        return new Issue(Level.WARNING, where, message);
    }

    /**
     * @param where the file or setting
     * @param message what happened
     * @return a note, for things that are fine but worth knowing
     */
    public static Issue note(final String where, final String message) {
        return new Issue(Level.NOTE, where, message);
    }
}
