package dev.vertcode.kiln.common;

import java.net.URI;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;

import org.jspecify.annotations.NullMarked;

/**
 * The Java pack of one pack in the index: where its zip is, what it hashes to and which servers
 * wear it.
 *
 * @param id the pack id, the folder it is published under
 * @param servers the server names that wear it, lower case; a trailing {@code *} matches a prefix,
 *     {@code *} alone every server no other pack names
 * @param version the pack's version
 * @param url the zip, already resolved against the index
 * @param sha1 the zip's SHA-1 as 40 lower case hex characters
 */
@NullMarked
public record JavaPack(String id, List<String> servers, String version, URI url, String sha1) {

    private static final int SHORT_HASH_LENGTH = 7;

    /**
     * The id the client knows this build by. It follows the hash, so a new build is a new pack to
     * the client and the same build is never downloaded or reloaded twice.
     *
     * @return the pack id sent to the client
     */
    public UUID clientId() {
        return UUID.nameUUIDFromBytes(this.hash());
    }

    /**
     * @return the SHA-1 as bytes, the way a pack offer carries it
     */
    public byte[] hash() {
        return HexFormat.of().parseHex(this.sha1);
    }

    /**
     * @return the first characters of the hash, enough to tell two builds apart in chat
     */
    public String shortHash() {
        return this.sha1.substring(0, SHORT_HASH_LENGTH);
    }
}
