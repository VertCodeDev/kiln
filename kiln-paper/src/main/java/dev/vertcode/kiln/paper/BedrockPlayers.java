package dev.vertcode.kiln.paper;

import java.lang.reflect.Method;
import java.util.UUID;

import org.bukkit.Bukkit;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/**
 * Tells Bedrock players apart. Floodgate is asked when it is installed; otherwise a Floodgate id,
 * whose upper half is all zeros, is taken as a Bedrock player, which is what Floodgate gives every
 * Bedrock player behind a proxy.
 */
@NullMarked
public final class BedrockPlayers {

    private final @Nullable Object api;
    private final @Nullable Method isFloodgatePlayer;

    /**
     * Look Floodgate up once.
     */
    public BedrockPlayers() {
        Object found = null;
        Method method = null;
        if (Bukkit.getPluginManager().getPlugin("floodgate") != null) {
            try {
                Class<?> type = Class.forName("org.geysermc.floodgate.api.FloodgateApi");
                found = type.getMethod("getInstance").invoke(null);
                method = type.getMethod("isFloodgatePlayer", UUID.class);
            } catch (final ReflectiveOperationException | LinkageError exception) {
                found = null;
                method = null;
            }
        }

        this.api = found;
        this.isFloodgatePlayer = method;
    }

    /**
     * @param playerId a player's id
     * @return whether they play on Bedrock
     */
    public boolean is(final UUID playerId) {
        if (this.api != null && this.isFloodgatePlayer != null) {
            try {
                return Boolean.TRUE.equals(this.isFloodgatePlayer.invoke(this.api, playerId));
            } catch (final ReflectiveOperationException exception) {
                return playerId.getMostSignificantBits() == 0L;
            }
        }

        return playerId.getMostSignificantBits() == 0L;
    }
}
