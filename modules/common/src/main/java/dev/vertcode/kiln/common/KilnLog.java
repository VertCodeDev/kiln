package dev.vertcode.kiln.common;

import org.jspecify.annotations.NullMarked;

/**
 * Where the shared code writes what it did: the plugin's own logger on each platform.
 */
@NullMarked
public interface KilnLog {

    /**
     * @param message something that went as planned
     */
    void info(String message);

    /**
     * @param message something that went wrong and was worked around
     */
    void warn(String message);
}
