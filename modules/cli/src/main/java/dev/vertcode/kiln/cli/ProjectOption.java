package dev.vertcode.kiln.cli;

import java.io.IOException;
import java.nio.file.Path;

import org.jspecify.annotations.NullMarked;
import picocli.CommandLine.Option;

import dev.vertcode.kiln.config.KilnConfig;

/**
 * The {@code -p} option every command shares: which project to work on.
 */
@NullMarked
public final class ProjectOption {

    @Option(names = {"-p", "--project"}, description = "The project folder or its kiln.yml (default: the current folder).")
    private Path project = Path.of(".");

    /**
     * @return the project's settings
     * @throws IOException when kiln.yml cannot be read
     */
    public KilnConfig load() throws IOException {
        return KilnConfig.load(this.project.toAbsolutePath().normalize());
    }

    /**
     * @return the project folder as typed
     */
    public Path folder() {
        return this.project.toAbsolutePath().normalize();
    }
}
