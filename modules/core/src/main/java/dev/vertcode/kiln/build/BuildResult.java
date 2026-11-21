package dev.vertcode.kiln.build;

import java.util.List;
import java.util.Optional;

import org.jspecify.annotations.NullMarked;

import dev.vertcode.kiln.check.Issue;
import dev.vertcode.kiln.check.Level;
import dev.vertcode.kiln.pack.PackVersion;

/**
 * What a build made and found.
 *
 * @param version the version it was built as
 * @param java the Java pack
 * @param compat the Java pack without overlays, when {@code publish.compat} asks for it
 * @param bedrock the Bedrock pack, unless {@code bedrock.enabled} is off
 * @param mappings the Geyser item mappings, when the pack has custom items
 * @param menus the {@code menus.json} for Kiln's Paper plugin, when {@code kiln.yml} has menus
 * @param icons the {@code icons.json} for Kiln's Paper plugin, when the font has bitmap glyphs
 * @param issues everything worth telling the user, errors first
 */
@NullMarked
public record BuildResult(
    PackVersion version,
    BuiltPack java,
    Optional<BuiltPack> compat,
    Optional<BuiltPack> bedrock,
    Optional<BuiltPack> mappings,
    Optional<BuiltPack> menus,
    Optional<BuiltPack> icons,
    List<Issue> issues
) {

    /**
     * @return whether anything is an error, which stops a publish
     */
    public boolean failed() {
        for (Issue issue : this.issues) {
            if (issue.level() == Level.ERROR) {
                return true;
            }
        }

        return false;
    }
}
