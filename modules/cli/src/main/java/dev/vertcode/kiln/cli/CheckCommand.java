package dev.vertcode.kiln.cli;

import java.util.concurrent.Callable;

import org.jspecify.annotations.NullMarked;
import picocli.CommandLine.Command;
import picocli.CommandLine.Mixin;

import dev.vertcode.kiln.build.BuildResult;
import dev.vertcode.kiln.build.KilnBuild;
import dev.vertcode.kiln.config.KilnConfig;

/**
 * {@code kiln check}: builds without the generate steps and prints everything it found, notes
 * included, so a pull request can be checked before it is merged.
 */
@NullMarked
@Command(name = "check", description = "Build without generating and list every problem, notes included.")
public final class CheckCommand implements Callable<Integer> {

    @Mixin
    private ProjectOption project = new ProjectOption();

    @Override
    public Integer call() throws Exception {
        KilnConfig config = this.project.load();
        BuildResult result = new KilnBuild(config, line -> { }).run(false, false);
        Output.issues(result.issues(), true);
        return result.failed() ? 1 : 0;
    }
}
