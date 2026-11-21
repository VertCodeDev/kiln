package dev.vertcode.kiln.common;

import java.net.URI;

import org.jspecify.annotations.NullMarked;

/**
 * One file of one pack, as the index names it: its Bedrock pack or its Geyser item mappings.
 *
 * @param id the pack's id
 * @param version the pack's version
 * @param location where the file is, resolved against the index
 * @param sha1 the file's SHA-1
 * @param suffix the file's ending in the cache, {@code .mcpack} or {@code .geyser.json}
 */
@NullMarked
public record IndexEntry(String id, String version, URI location, String sha1, String suffix) {

    /**
     * @return the name the file is cached under, unique per build
     */
    public String cacheName() {
        return this.id + "-" + this.sha1 + this.suffix;
    }
}
