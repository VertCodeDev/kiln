package dev.vertcode.kiln.build;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;

import org.jspecify.annotations.NullMarked;

import dev.vertcode.kiln.bedrock.BedrockOutput;
import dev.vertcode.kiln.bedrock.BedrockPackBuilder;
import dev.vertcode.kiln.check.Issue;
import dev.vertcode.kiln.config.GenerateStep;
import dev.vertcode.kiln.config.KilnConfig;
import dev.vertcode.kiln.font.IconList;
import dev.vertcode.kiln.java.JavaPackBuilder;
import dev.vertcode.kiln.pack.PackTree;
import dev.vertcode.kiln.pack.PackVersion;
import dev.vertcode.kiln.pack.StableZip;

/**
 * Runs a whole build: the generate steps, then the merged sources into a Java zip and a Bedrock
 * pack in {@code build/kiln/}. Nothing is uploaded here; {@code Publisher} does that.
 */
@NullMarked
public final class KilnBuild {

    private static final String STEP_FAILED = "generate step %s stopped with exit code %d";

    private final KilnConfig config;
    private final Consumer<String> log;

    /**
     * @param config the project's settings
     * @param log where progress lines go
     */
    public KilnBuild(final KilnConfig config, final Consumer<String> log) {
        this.config = config;
        this.log = log;
    }

    /**
     * @param generate whether to run the generate steps first
     * @param compat whether to also build the Java pack without overlays
     * @return what was built and found
     * @throws IOException when a source cannot be read or an output cannot be written
     */
    public BuildResult run(final boolean generate, final boolean compat) throws IOException {
        if (generate) {
            for (GenerateStep step : this.config.generate()) {
                this.generate(step);
            }
        }

        List<Issue> issues = new ArrayList<>();
        List<String> skipped = new ArrayList<>();
        PackTree tree = PackTree.read(this.config.sources(), skipped);
        for (String source : skipped) {
            issues.add(Issue.note(source, "is not there yet, so the build goes on without it"));
        }

        PackVersion version = PackVersion.resolve(this.config.pack(), this.config.root());
        Path out = this.config.buildFolder();
        Files.createDirectories(out);
        String base = this.config.pack().id() + "-" + version.fileTag();

        Map<String, byte[]> javaFiles = JavaPackBuilder.files(tree, this.config.pack(), this.config.java(), version, issues);
        BuiltPack java = this.write(out.resolve(base + ".zip"), StableZip.write(javaFiles));
        this.log.accept("Java pack     " + java.name() + "  " + javaFiles.size() + " files  sha1 " + java.sha1());

        Optional<BuiltPack> icons = Optional.empty();
        Optional<byte[]> iconList = IconList.build(tree, this.config.bedrock().enabled(), issues);
        if (iconList.isPresent()) {
            icons = Optional.of(this.write(out.resolve(base + ".icons.json"), iconList.get()));
            this.log.accept("Icons         " + icons.get().name());
        }

        Optional<BuiltPack> compatPack = Optional.empty();
        if (compat) {
            Map<String, byte[]> plain = JavaPackBuilder.withoutOverlays(javaFiles);
            compatPack = Optional.of(this.write(out.resolve(this.config.pack().id() + "-compat-" + version.fileTag() + ".zip"), StableZip.write(plain)));
            this.log.accept("Compat pack   " + compatPack.get().name());
        }

        Optional<BuiltPack> bedrock = Optional.empty();
        Optional<BuiltPack> mappings = Optional.empty();
        Optional<BuiltPack> menus = Optional.empty();
        if (this.config.bedrock().enabled()) {
            BedrockOutput output = BedrockPackBuilder.build(tree, this.config, version, issues);
            bedrock = Optional.of(this.write(out.resolve(base + ".mcpack"), StableZip.write(output.files())));
            this.log.accept("Bedrock pack  " + bedrock.get().name() + "  " + output.files().size() + " files");
            if (output.mappings().isPresent()) {
                mappings = Optional.of(this.write(out.resolve(base + ".geyser.json"), output.mappings().get()));
                this.log.accept("Geyser items  " + mappings.get().name());
            }

            if (output.menus().isPresent()) {
                menus = Optional.of(this.write(out.resolve(base + ".menus.json"), output.menus().get()));
                this.log.accept("Menus         " + menus.get().name() + "  " + this.config.menus().size() + " menus");
            }
        }

        issues.sort(Comparator.comparing(Issue::level).reversed());
        return new BuildResult(version, java, compatPack, bedrock, mappings, menus, icons, List.copyOf(issues));
    }

    private BuiltPack write(final Path file, final byte[] bytes) throws IOException {
        Files.write(file, bytes);
        Files.writeString(file.resolveSibling(file.getFileName() + ".sha1"), StableZip.sha1(bytes) + "\n");
        return new BuiltPack(file, bytes, StableZip.sha1(bytes));
    }

    private void generate(final GenerateStep step) throws IOException {
        this.log.accept("Generate      " + step.name());
        Process process = new ProcessBuilder(step.command()).directory(step.folder().toFile()).redirectErrorStream(true).start();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                this.log.accept("  " + line);
            }
        }

        try {
            int code = process.waitFor();
            if (code != 0) {
                throw new IOException(String.format(STEP_FAILED, step.name(), code));
            }
        } catch (final InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IOException("interrupted while running " + step.name(), exception);
        }
    }
}
