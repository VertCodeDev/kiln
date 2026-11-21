package dev.vertcode.kiln.config;

import java.util.List;

import org.jspecify.annotations.NullMarked;

/**
 * Where a publish uploads to and which servers wear the pack: {@code publish:} in
 * {@code kiln.yml}.
 *
 * @param storage the storage provider and its options
 * @param index the index file's key in the storage; every pack file goes in the folder it is in,
 *     so the index can name files relative to itself
 * @param servers the server names that wear the pack, {@code *} and {@code prefix*} allowed
 * @param compat whether to also publish a {@code <id>-compat} variant without overlays, for
 *     clients that fail to load the full pack
 */
@NullMarked
public record PublishSettings(Section storage, String index, List<String> servers, boolean compat) {

    /**
     * @param section the {@code publish:} block
     * @return its settings
     */
    public static PublishSettings parse(final Section section) {
        List<String> servers = section.strings("servers");
        return new PublishSettings(
            section.section("storage"),
            section.string("index", "packs.json"),
            servers.isEmpty() ? List.of("*") : List.copyOf(servers),
            section.bool("compat", false)
        );
    }
}
