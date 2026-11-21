package dev.vertcode.kiln.config;

import java.nio.file.Path;
import java.util.Optional;

import org.jspecify.annotations.NullMarked;

/**
 * One layer of the pack: a folder of pack files, or a zip another tool built.
 *
 * @param label what messages call it ({@code pack/}, {@code hyperion})
 * @param path the folder or zip
 * @param zip whether it is a zip
 * @param optional whether a missing path is skipped instead of failing the build
 */
@NullMarked
public record SourceSettings(String label, Path path, boolean zip, boolean optional) {

    /**
     * @param root the folder relative paths start from
     * @param path a folder or zip, as {@code sources:} names it
     * @return the layer
     */
    public static SourceSettings folder(final Path root, final String path) {
        Path resolved = root.resolve(path).normalize();
        return new SourceSettings(path, resolved, path.endsWith(".zip"), false);
    }

    /**
     * The Hyperion layer, when {@code integrations.hyperion} switches it on. It goes first, so the
     * project's own files win a path both have. A server without Hyperion leaves the block out,
     * and a missing zip is skipped, since Hyperion writes it only once it has built its pack.
     *
     * @param root the folder relative paths start from
     * @param section the {@code integrations.hyperion:} block
     * @return the layer, or empty when Hyperion is not used
     */
    public static Optional<SourceSettings> hyperion(final Path root, final Section section) {
        if (!section.bool("enabled", section.has("from"))) {
            return Optional.empty();
        }

        String from = section.string("from", "plugins/Hyperion/hyperion-pack.zip");
        return Optional.of(new SourceSettings("hyperion", root.resolve(from).normalize(), true, true));
    }
}
