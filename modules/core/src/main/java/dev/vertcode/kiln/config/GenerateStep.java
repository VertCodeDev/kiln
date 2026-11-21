package dev.vertcode.kiln.config;

import java.nio.file.Path;
import java.util.List;

import org.jspecify.annotations.NullMarked;

/**
 * A command that writes pack files before a build, such as a script that draws rank tags:
 * {@code generate:} in {@code kiln.yml}.
 *
 * @param name what the build log calls it
 * @param command the program and its arguments
 * @param folder the folder it runs in
 */
@NullMarked
public record GenerateStep(String name, List<String> command, Path folder) {

    private static final String EMPTY = "%s.run is empty";

    /**
     * @param root the folder relative paths start from
     * @param section one entry of {@code generate:}
     * @return the step
     */
    public static GenerateStep parse(final Path root, final Section section) {
        List<String> command = section.strings("run");
        if (command.isEmpty()) {
            throw new KilnConfigException(String.format(EMPTY, section.path()));
        }

        Path folder = root.resolve(section.string("in", ".")).normalize();
        return new GenerateStep(section.string("name", String.join(" ", command)), List.copyOf(command), folder);
    }
}
