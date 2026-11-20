package dev.vertcode.kiln.geyser;

import java.net.URI;

import org.jspecify.annotations.NullMarked;

/**
 * One pack's Bedrock file, as the index names it.
 *
 * @param id the pack's id
 * @param version the pack's version
 * @param location where the file is, resolved against the index
 * @param sha1 the file's SHA-1
 */
@NullMarked
public record BedrockEntry(String id, String version, URI location, String sha1) {

    /**
     * @return the name the file is cached under, unique per build
     */
    public String cacheName() {
        return this.id + "-" + this.sha1 + ".mcpack";
    }
}
