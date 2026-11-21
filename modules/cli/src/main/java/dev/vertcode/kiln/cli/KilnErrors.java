package dev.vertcode.kiln.cli;

import java.io.IOException;

import org.jspecify.annotations.NullMarked;
import picocli.CommandLine;
import picocli.CommandLine.IExecutionExceptionHandler;
import picocli.CommandLine.ParseResult;

import dev.vertcode.kiln.config.KilnConfigException;

/**
 * Prints a failed command's reason as one line instead of a stack trace, for the mistakes a user
 * can fix: a wrong setting, a missing file, an upload that was refused. Anything else keeps its
 * stack trace, since that is a bug in Kiln.
 */
@NullMarked
public final class KilnErrors implements IExecutionExceptionHandler {

    @Override
    public int handleExecutionException(final Exception exception, final CommandLine command, final ParseResult result) {
        if (exception instanceof KilnConfigException || exception instanceof IOException || exception instanceof IllegalArgumentException) {
            command.getErr().println(Output.red("error: ") + exception.getMessage());
            return 1;
        }

        exception.printStackTrace(command.getErr());
        return 2;
    }
}
