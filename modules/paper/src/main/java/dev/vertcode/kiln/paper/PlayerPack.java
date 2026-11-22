package dev.vertcode.kiln.paper;

import java.time.Instant;

import dev.vertcode.kiln.common.JavaPack;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/**
 * What the server knows about one player's pack right now.
 *
 * @param state where their client is with the pack
 * @param pack the build that state is about, or {@code null} when there is none
 * @param current whether that build is the one the server sends now
 * @param compat whether they are on the compat build, because their client could not load the
 *     normal one
 * @param since when their client got into this state, or {@code null} when it never answered
 */
@NullMarked
public record PlayerPack(PackState state, @Nullable JavaPack pack, boolean current, boolean compat, @Nullable Instant since) {
}
