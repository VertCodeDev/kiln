package dev.vertcode.kiln.velocity;

import java.lang.reflect.Method;
import java.util.UUID;

import com.velocitypowered.api.proxy.Player;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/**
 * Tells Bedrock players apart. Floodgate is asked when the proxy has it; otherwise a player whose
 * name starts with Floodgate's {@code .} or whose id has an all-zero upper half is taken as one.
 */
@NullMarked
public final class Bedrock {

    private static final String FLOODGATE_API = "org.geysermc.floodgate.api.FloodgateApi";
    private static final String NAME_PREFIX = ".";

    private final @Nullable Object floodgate;
    private final @Nullable Method isFloodgatePlayer;

    /**
     * Look Floodgate up once.
     */
    public Bedrock() {
        Object api = null;
        Method check = null;
        try {
            Class<?> type = Class.forName(FLOODGATE_API, true, Bedrock.class.getClassLoader());
            api = type.getMethod("getInstance").invoke(null);
            check = type.getMethod("isFloodgatePlayer", UUID.class);
        } catch (final ReflectiveOperationException | LinkageError | RuntimeException exception) {
            api = null;
            check = null;
        }

        this.floodgate = api;
        this.isFloodgatePlayer = check;
    }

    /**
     * @param player a player on the proxy
     * @return whether they play from a Bedrock client
     */
    public boolean is(final Player player) {
        UUID playerId = player.getUniqueId();
        if (this.floodgate != null && this.isFloodgatePlayer != null) {
            try {
                if (Boolean.TRUE.equals(this.isFloodgatePlayer.invoke(this.floodgate, playerId))) {
                    return true;
                }
            } catch (final ReflectiveOperationException | RuntimeException exception) {
                // Fall through to the login.
            }
        }

        return player.getUsername().startsWith(NAME_PREFIX) || playerId.getMostSignificantBits() == 0L;
    }
}
