package dev.vertcode.kiln.pack;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.jspecify.annotations.NullMarked;

import dev.vertcode.kiln.config.PackSettings;

/**
 * A pack's version: three numbers and, when it came from git, the commit it was built from.
 * {@code auto} counts the project's commits, so every commit that reaches the main branch is a
 * newer pack: {@code 1.0.214} built from {@code a1b2c3d}.
 *
 * @param major the first number
 * @param minor the second number
 * @param patch the third number
 * @param commit the short commit hash, or empty for a fixed version or a folder without git
 */
@NullMarked
public record PackVersion(int major, int minor, int patch, Optional<String> commit) {

    private static final Pattern NUMBERS = Pattern.compile("(\\d+)\\.(\\d+)\\.(\\d+)");
    private static final String BAD_VERSION = "pack.version must be auto or three numbers such as 1.4.0 (was %s)";

    /**
     * Work out the version a build gets.
     *
     * @param settings the pack's settings
     * @param root the project folder, where git is asked
     * @return the version
     */
    public static PackVersion resolve(final PackSettings settings, final Path root) {
        if (!PackSettings.AUTO.equals(settings.version())) {
            Matcher matcher = NUMBERS.matcher(settings.version());
            if (!matcher.matches()) {
                throw new IllegalArgumentException(String.format(BAD_VERSION, settings.version()));
            }

            return new PackVersion(Integer.parseInt(matcher.group(1)), Integer.parseInt(matcher.group(2)), Integer.parseInt(matcher.group(3)), Optional.empty());
        }

        Optional<String> count = git(root, "rev-list", "--count", "HEAD");
        Optional<String> commit = git(root, "rev-parse", "--short=7", "HEAD");
        if (count.isEmpty()) {
            return new PackVersion(0, 0, 0, Optional.empty());
        }

        return new PackVersion(1, 0, Integer.parseInt(count.get()), commit);
    }

    /**
     * @return the version people read, {@code 1.0.214}
     */
    public String text() {
        return this.major + "." + this.minor + "." + this.patch;
    }

    /**
     * @return the part of a file name that tells builds apart, {@code 1.0.214-a1b2c3d}
     */
    public String fileTag() {
        return this.commit.map(hash -> this.text() + "-" + hash).orElse(this.text());
    }

    /**
     * @return the three numbers, as a Bedrock manifest wants them
     */
    public List<Integer> numbers() {
        return List.of(this.major, this.minor, this.patch);
    }

    private static Optional<String> git(final Path root, final String... arguments) {
        String[] command = new String[arguments.length + 1];
        command[0] = "git";
        System.arraycopy(arguments, 0, command, 1, arguments.length);
        try {
            Process process = new ProcessBuilder(command).directory(root.toFile()).redirectErrorStream(true).start();
            String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8).trim();
            if (!process.waitFor(10, TimeUnit.SECONDS) || process.exitValue() != 0 || output.isEmpty()) {
                return Optional.empty();
            }

            return Optional.of(output);
        } catch (final IOException exception) {
            return Optional.empty();
        } catch (final InterruptedException exception) {
            Thread.currentThread().interrupt();
            return Optional.empty();
        }
    }
}
