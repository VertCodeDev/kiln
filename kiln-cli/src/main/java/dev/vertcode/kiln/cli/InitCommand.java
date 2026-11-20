package dev.vertcode.kiln.cli;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.Callable;

import org.jspecify.annotations.NullMarked;
import picocli.CommandLine.Command;
import picocli.CommandLine.Mixin;
import picocli.CommandLine.Option;

import dev.vertcode.kiln.config.KilnConfig;

/**
 * {@code kiln init}: a {@code kiln.yml} and an empty pack folder to start from. Never overwrites a
 * file that is already there.
 */
@NullMarked
@Command(name = "init", description = "Start a project: a kiln.yml and an empty pack folder.")
public final class InitCommand implements Callable<Integer> {

    @Mixin
    private ProjectOption project = new ProjectOption();

    @Option(names = "--id", required = true, description = "The pack's id: lower case letters, digits, - and _.")
    private String id = "";

    @Override
    public Integer call() throws Exception {
        Path folder = this.project.folder();
        Path config = folder.resolve(KilnConfig.FILE_NAME);
        if (Files.exists(config)) {
            System.out.println(Output.yellow(KilnConfig.FILE_NAME + " is already there; nothing changed."));
            return 1;
        }

        Files.createDirectories(folder.resolve("pack/assets/" + this.id + "/textures"));
        Files.writeString(config, """
            # Kiln: one file for the Java pack and the Bedrock pack. https://github.com/VertCodeDev/kiln
            pack:
              id: %1$s
              name: %1$s
              description: "%1$s resource pack"
              version: auto          # 1.0.<commits> from git, or a fixed 1.0.0

            # The folders (or zips) the pack is made of. A later one wins a path both have.
            sources:
              - pack

            # Commands that write pack files before a build, such as a script that draws art.
            # generate:
            #   - name: rank tags
            #     run: [python3, scripts/generate_rank_tags.py]

            java:
              pack-format: 75        # used only when no source has its own pack.mcmeta

            bedrock:
              enabled: true

            # integrations:
            #   hyperion:
            #     from: ../server/plugins/Hyperion/hyperion-pack.zip

            # publish:
            #   index: packs/packs.json
            #   servers: ["*"]
            #   storage:
            #     type: local        # or s3 for AWS, Cloudflare R2, MinIO
            #     folder: ../server/plugins/Kiln/packs
            """.formatted(this.id));
        System.out.println(Output.green("Made " + KilnConfig.FILE_NAME + " and pack/. Run kiln build next."));
        return 0;
    }
}
