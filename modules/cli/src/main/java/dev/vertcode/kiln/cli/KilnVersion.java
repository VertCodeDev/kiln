package dev.vertcode.kiln.cli;

import org.jspecify.annotations.NullMarked;
import picocli.CommandLine.IVersionProvider;

/**
 * Answers {@code kiln --version} from the jar's manifest.
 */
@NullMarked
public final class KilnVersion implements IVersionProvider {

    @Override
    public String[] getVersion() {
        String version = KilnVersion.class.getPackage().getImplementationVersion();
        return new String[] {"kiln " + (version == null ? "dev" : version)};
    }
}
