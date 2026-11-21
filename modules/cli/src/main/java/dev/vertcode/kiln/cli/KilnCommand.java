package dev.vertcode.kiln.cli;

import org.jspecify.annotations.NullMarked;
import picocli.CommandLine;
import picocli.CommandLine.Command;

/**
 * {@code kiln}: builds, checks and publishes resource packs for Java and Bedrock from one
 * {@code kiln.yml}.
 */
@NullMarked
@Command(
    name = "kiln",
    mixinStandardHelpOptions = true,
    versionProvider = KilnVersion.class,
    description = "Builds Java and Bedrock resource packs from one kiln.yml, and publishes them.",
    subcommands = {InitCommand.class, BuildCommand.class, CheckCommand.class, PreviewCommand.class, PublishCommand.class}
)
public final class KilnCommand implements Runnable {

    /**
     * @param arguments what was typed after {@code kiln}
     */
    public static void main(final String[] arguments) {
        int code = new CommandLine(new KilnCommand()).setExecutionExceptionHandler(new KilnErrors()).execute(arguments);
        System.exit(code);
    }

    @Override
    public void run() {
        new CommandLine(this).usage(System.out);
    }
}
