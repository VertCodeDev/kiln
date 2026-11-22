package dev.vertcode.kiln.paper;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import org.jspecify.annotations.NullMarked;

/**
 * Everybody online sorted by how they stand with the pack, for {@code /kiln players}.
 *
 * @param loaded who wears the build the server sends now
 * @param behind who wears an older build
 * @param pending who is still looking at the prompt, downloading or loading
 * @param missing who plays without it: declined, or a download or load that failed
 * @param bedrock the Bedrock players, who never get this pack
 */
@NullMarked
public record PackSummary(List<String> loaded, List<String> behind, List<String> pending, List<String> missing, List<String> bedrock) {

    /**
     * Sort players by their pack.
     *
     * @param players every online player's name and what the server knows about their pack
     * @return the players in their groups, each in name order
     */
    public static PackSummary of(final Map<String, PlayerPack> players) {
        Map<Group, List<String>> groups = new EnumMap<>(Group.class);
        for (Group group : Group.values()) {
            groups.put(group, new ArrayList<>());
        }

        for (Map.Entry<String, PlayerPack> entry : players.entrySet()) {
            groups.get(Group.of(entry.getValue())).add(entry.getKey());
        }

        for (List<String> names : groups.values()) {
            names.sort(String.CASE_INSENSITIVE_ORDER);
        }

        return new PackSummary(
            Collections.unmodifiableList(groups.get(Group.LOADED)),
            Collections.unmodifiableList(groups.get(Group.BEHIND)),
            Collections.unmodifiableList(groups.get(Group.PENDING)),
            Collections.unmodifiableList(groups.get(Group.MISSING)),
            Collections.unmodifiableList(groups.get(Group.BEDROCK))
        );
    }

    /**
     * @return how many players were sorted
     */
    public int total() {
        return this.loaded.size() + this.behind.size() + this.pending.size() + this.missing.size() + this.bedrock.size();
    }

    private enum Group {
        LOADED, BEHIND, PENDING, MISSING, BEDROCK;

        static Group of(final PlayerPack pack) {
            PackState state = pack.state();
            if (state == PackState.BEDROCK) {
                return BEDROCK;
            }

            if (state == PackState.LOADED) {
                return pack.current() ? LOADED : BEHIND;
            }

            // While no pack is sent nobody is missing one: they count as waiting.
            return state.missing() ? MISSING : PENDING;
        }
    }
}
