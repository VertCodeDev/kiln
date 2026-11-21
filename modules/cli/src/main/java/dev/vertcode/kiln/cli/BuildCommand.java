package dev.vertcode.kiln.cli;

import java.util.concurrent.Callable;

import org.jspecify.annotations.NullMarked;
import picocli.CommandLine.Command;
import picocli.CommandLine.Mixin;
import picocli.CommandLine.Option;

import dev.vertcode.kiln.build.BuildResult;
import dev.vertcode.kiln.build.KilnBuild;
import dev.vertcode.kiln.config.KilnConfig;

/**
 * {@code kiln build}: the generate steps, then the Java zip and the Bedrock pack in
 * {@code build/kiln/}.
 */
@NullMarked
@Command(name = "build", description = "Build the Java and Bedrock packs into build/kiln/.")
public final class BuildCommand implements Callable<Integer> {

    @Mixin
    private ProjectOption project = new ProjectOption();

    @Option(names = "--skip-generate", description = "Do not run the generate steps first.")
    private boolean skipGenerate;

    @Option(names = "--notes", description = "Also print notes, such as glyphs that stay Java only.")
    private boolean notes;

    @Override
    public Integer call() throws Exception {
        KilnConfig config = this.project.load();
        boolean compat = config.publish().map(publish -> publish.compat()).orElse(false);
        BuildResult result = new KilnBuild(config, System.out::println).run(!this.skipGenerate, compat);
        System.out.println(Output.grey("Version       " + result.version().fileTag()));
        Output.issues(result.issues(), this.notes);
        return result.failed() ? 1 : 0;
    }
}
