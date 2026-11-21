package dev.vertcode.kiln.cli;

import java.util.concurrent.Callable;

import org.jspecify.annotations.NullMarked;
import picocli.CommandLine.Command;
import picocli.CommandLine.Mixin;
import picocli.CommandLine.Option;

import dev.vertcode.kiln.build.BuildResult;
import dev.vertcode.kiln.build.KilnBuild;
import dev.vertcode.kiln.config.KilnConfig;
import dev.vertcode.kiln.config.KilnConfigException;
import dev.vertcode.kiln.config.PublishSettings;
import dev.vertcode.kiln.publish.Publisher;
import dev.vertcode.kiln.storage.Storage;
import dev.vertcode.kiln.storage.StorageProviders;

/**
 * {@code kiln publish}: builds, then uploads both packs to the storage in {@code publish:} and
 * points the index at them. A build with errors is never uploaded.
 */
@NullMarked
@Command(name = "publish", description = "Build, upload both packs and update the index.")
public final class PublishCommand implements Callable<Integer> {

    private static final String NO_PUBLISH = "kiln.yml has no publish: block, so there is nowhere to publish to";

    @Mixin
    private ProjectOption project = new ProjectOption();

    @Option(names = "--dry-run", description = "Build and say what would be uploaded, without uploading.")
    private boolean dryRun;

    @Option(names = "--skip-generate", description = "Do not run the generate steps first.")
    private boolean skipGenerate;

    @Override
    public Integer call() throws Exception {
        KilnConfig config = this.project.load();
        PublishSettings settings = config.publish().orElseThrow(() -> new KilnConfigException(NO_PUBLISH));
        Storage storage = StorageProviders.create(settings.storage(), config.root());
        BuildResult result = new KilnBuild(config, System.out::println).run(!this.skipGenerate, settings.compat());
        Output.issues(result.issues(), false);
        if (result.failed()) {
            return 1;
        }

        new Publisher(config, settings, storage, System.out::println).publish(result, this.dryRun);
        System.out.println(Output.green(this.dryRun ? "Dry run done, nothing uploaded." : "Published " + result.version().fileTag() + "."));
        return 0;
    }
}
