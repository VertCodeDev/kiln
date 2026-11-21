package dev.vertcode.kiln.velocity;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import org.jspecify.annotations.NullMarked;

/**
 * Remembers who gets the compat build of the pack, for as long as they are on the proxy. A client
 * that cannot load the full pack says so again on its next visit and is moved over again then, so
 * nothing is kept past a session.
 */
@NullMarked
public final class PackChoices {

    private final Set<UUID> compat = ConcurrentHashMap.newKeySet();

    /**
     * @param playerId a player
     * @return whether they get the compat build
     */
    public boolean isCompat(final UUID playerId) {
        return this.compat.contains(playerId);
    }

    /**
     * @param playerId the player
     * @param compat whether they get the compat build for the rest of their session
     */
    public void set(final UUID playerId, final boolean compat) {
        if (compat) {
            this.compat.add(playerId);
        } else {
            this.compat.remove(playerId);
        }
    }

    /**
     * @param playerId a player who left
     */
    public void forget(final UUID playerId) {
        this.compat.remove(playerId);
    }
}
