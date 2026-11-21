package dev.vertcode.kiln.config;

import org.jspecify.annotations.NullMarked;

/**
 * Thrown when {@code kiln.yml} is missing a key, has one of the wrong type, or points at a file
 * that is not there. The message names the key, so it can be shown to the user as it is.
 */
@NullMarked
public final class KilnConfigException extends RuntimeException {

    /**
     * @param message what is wrong and where
     */
    public KilnConfigException(final String message) {
        super(message);
    }
}
