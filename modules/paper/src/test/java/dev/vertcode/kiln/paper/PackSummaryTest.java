package dev.vertcode.kiln.paper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URI;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import dev.vertcode.kiln.common.JavaPack;
import org.jspecify.annotations.NullMarked;
import org.junit.jupiter.api.Test;

/**
 * Sorts players by their pack the way {@code /kiln players} shows them.
 */
@NullMarked
class PackSummaryTest {

    private static final JavaPack PACK = new JavaPack("demo", List.of("*"), "1.0.0", URI.create("https://packs.example.com/demo.zip"), "a".repeat(40));

    private static PlayerPack of(final PackState state, final boolean current) {
        return new PlayerPack(state, PACK, current, false, Instant.EPOCH);
    }

    @Test
    void everyPlayerLandsInOneGroupInNameOrder() {
        Map<String, PlayerPack> players = new LinkedHashMap<>();
        players.put("zoe", of(PackState.LOADED, true));
        players.put("Adam", of(PackState.LOADED, true));
        players.put("old", of(PackState.LOADED, false));
        players.put("prompt", of(PackState.OFFERED, true));
        players.put("fresh", new PlayerPack(PackState.WAITING, null, false, false, null));
        players.put("no", of(PackState.DECLINED, true));
        players.put("broken", of(PackState.FAILED_DOWNLOAD, true));
        players.put("phone", new PlayerPack(PackState.BEDROCK, null, false, false, null));

        PackSummary summary = PackSummary.of(players);

        assertEquals(List.of("Adam", "zoe"), summary.loaded());
        assertEquals(List.of("old"), summary.behind());
        assertEquals(List.of("fresh", "prompt"), summary.pending());
        assertEquals(List.of("broken", "no"), summary.missing());
        assertEquals(List.of("phone"), summary.bedrock());
        assertEquals(players.size(), summary.total());
    }

    @Test
    void nobodyOnlineIsAnEmptySummary() {
        PackSummary summary = PackSummary.of(Map.of());

        assertEquals(0, summary.total());
        assertTrue(summary.loaded().isEmpty());
    }

    @Test
    void onlyAStateThePlayerMustActOnCountsAsMissing() {
        for (PackState state : PackState.values()) {
            boolean stuck = state == PackState.DECLINED || state == PackState.FAILED_DOWNLOAD
                || state == PackState.FAILED_RELOAD || state == PackState.DISCARDED;

            assertEquals(stuck, state.missing(), state.name());
            assertTrue(!(state.missing() && state.pending()), state.name() + " is both missing and pending");
        }
    }
}
