package dev.vertcode.kiln.build;

import java.nio.file.Path;

import org.jspecify.annotations.NullMarked;

/**
 * One file a build wrote: a Java zip or a Bedrock pack.
 *
 * @param file where it was written
 * @param bytes its contents
 * @param sha1 its SHA-1, 40 lower case hex characters
 */
@NullMarked
public record BuiltPack(Path file, byte[] bytes, String sha1) {

    /**
     * @return its file name
     */
    public String name() {
        return this.file.getFileName().toString();
    }
}
