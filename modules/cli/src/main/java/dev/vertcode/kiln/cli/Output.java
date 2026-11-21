package dev.vertcode.kiln.cli;

import java.util.List;

import org.jspecify.annotations.NullMarked;

import dev.vertcode.kiln.check.Issue;
import dev.vertcode.kiln.check.Level;

/**
 * How the command prints: colours only when a terminal is reading, so CI logs stay clean.
 */
@NullMarked
public final class Output {

    private static final boolean COLOUR = System.console() != null && System.getenv("NO_COLOR") == null;

    private Output() {
    }

    /**
     * @param text any text
     * @return it in red, when colours are on
     */
    public static String red(final String text) {
        return paint("31", text);
    }

    /**
     * @param text any text
     * @return it in yellow, when colours are on
     */
    public static String yellow(final String text) {
        return paint("33", text);
    }

    /**
     * @param text any text
     * @return it in green, when colours are on
     */
    public static String green(final String text) {
        return paint("32", text);
    }

    /**
     * @param text any text
     * @return it in grey, when colours are on
     */
    public static String grey(final String text) {
        return paint("90", text);
    }

    /**
     * Print what a build or check found, worst first.
     *
     * @param issues the issues
     * @param notes whether to print notes too, not only warnings and errors
     */
    public static void issues(final List<Issue> issues, final boolean notes) {
        int errors = 0;
        int warnings = 0;
        for (Issue issue : issues) {
            if (issue.level() == Level.NOTE && !notes) {
                continue;
            }

            String label = switch (issue.level()) {
                case ERROR -> red("error  ");
                case WARNING -> yellow("warning");
                case NOTE -> grey("note   ");
            };
            System.out.println(label + " " + issue.where() + ": " + issue.message());
            if (issue.level() == Level.ERROR) {
                errors++;
            } else if (issue.level() == Level.WARNING) {
                warnings++;
            }
        }

        String summary = errors + " errors, " + warnings + " warnings";
        System.out.println(errors > 0 ? red(summary) : warnings > 0 ? yellow(summary) : green(summary));
    }

    private static String paint(final String code, final String text) {
        return COLOUR ? "\u001B[" + code + "m" + text + "\u001B[0m" : text;
    }
}
