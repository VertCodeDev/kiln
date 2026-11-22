package dev.vertcode.kiln.paper;

import org.jspecify.annotations.NullMarked;

/**
 * Where a player's client is with this server's pack, as the last thing it told the server.
 */
@NullMarked
public enum PackState {

    /** The server sends no pack, or has none to send. */
    OFF("no pack is sent", false),
    /** A Bedrock player: Geyser gives them the Bedrock pack, never this one. */
    BEDROCK("Bedrock, gets the Bedrock pack", false),
    /** Online, but the pack was not offered yet: the first seconds after a join. */
    WAITING("not offered yet", false),
    /** Offered, and the client has not answered. The player is looking at the prompt. */
    OFFERED("looking at the prompt", false),
    /** The player said yes and the client is downloading it. */
    ACCEPTED("downloading", false),
    /** Downloaded, and the client is loading it. */
    DOWNLOADED("loading", false),
    /** The client wears the pack. */
    LOADED("has the pack", false),
    /** The player said no, or has server packs turned off for this server. */
    DECLINED("declined it", true),
    /** The client could not download it. */
    FAILED_DOWNLOAD("could not download it", true),
    /** The client downloaded it and could not load it. */
    FAILED_RELOAD("could not load it", true),
    /** The client dropped the pack. */
    DISCARDED("dropped it", true);

    private final String label;
    private final boolean missing;

    PackState(final String label, final boolean missing) {
        this.label = label;
        this.missing = missing;
    }

    /**
     * @return the state in a few plain words, for staff
     */
    public String label() {
        return this.label;
    }

    /**
     * @return whether the player plays without the pack and will keep doing so until they act
     */
    public boolean missing() {
        return this.missing;
    }

    /**
     * @return whether the client is still on its way to wearing the pack
     */
    public boolean pending() {
        return this == WAITING || this == OFFERED || this == ACCEPTED || this == DOWNLOADED;
    }
}
