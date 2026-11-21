package dev.vertcode.kiln.publish;

import java.io.IOException;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;

import org.jspecify.annotations.NullMarked;

import dev.vertcode.kiln.bedrock.BedrockPackBuilder;
import dev.vertcode.kiln.build.BuildResult;
import dev.vertcode.kiln.build.BuiltPack;
import dev.vertcode.kiln.config.KilnConfig;
import dev.vertcode.kiln.config.PublishSettings;
import dev.vertcode.kiln.storage.Storage;

/**
 * Uploads a build and points the index at it. The pack files go up first and the index last, so a
 * proxy reading the index in between still finds the old files, which are never deleted.
 */
@NullMarked
public final class Publisher {

    private static final String BROKEN = "the build has errors; fix them before publishing";

    private final KilnConfig config;
    private final PublishSettings settings;
    private final Storage storage;
    private final Consumer<String> log;

    /**
     * @param config the project's settings
     * @param settings the publish settings
     * @param storage where to upload
     * @param log where progress lines go
     */
    public Publisher(final KilnConfig config, final PublishSettings settings, final Storage storage, final Consumer<String> log) {
        this.config = config;
        this.settings = settings;
        this.storage = storage;
        this.log = log;
    }

    /**
     * @param build what to publish
     * @param dryRun whether to only say what would be uploaded
     * @throws IOException when an upload fails
     */
    public void publish(final BuildResult build, final boolean dryRun) throws IOException {
        if (build.failed()) {
            throw new IOException(BROKEN);
        }

        String id = this.config.pack().id();
        String folder = this.folder();
        IndexFile java = this.upload(build.java(), "application/zip", folder, dryRun);
        Optional<IndexFile> bedrock = Optional.empty();
        if (build.bedrock().isPresent()) {
            IndexFile file = this.upload(build.bedrock().get(), "application/zip", folder, dryRun);
            bedrock = Optional.of(new IndexFile(file.file(), file.sha1(), Optional.of(BedrockPackBuilder.headerId(this.config.pack()).toString())));
        }

        Optional<IndexFile> mappings = Optional.empty();
        if (build.mappings().isPresent()) {
            mappings = Optional.of(this.upload(build.mappings().get(), "application/json", folder, dryRun));
        }

        Optional<IndexFile> menus = Optional.empty();
        if (build.menus().isPresent()) {
            menus = Optional.of(this.upload(build.menus().get(), "application/json", folder, dryRun));
        }

        PackIndex index = PackIndex.read(this.storage.get(this.settings.index()));
        index.put(id, this.settings.servers(), build.version().text(), java, bedrock, mappings, menus);
        if (build.icons().isPresent()) {
            index.putIcons(id, this.upload(build.icons().get(), "application/json", folder, dryRun));
        }

        if (build.compat().isPresent()) {
            IndexFile compat = this.upload(build.compat().get(), "application/zip", folder, dryRun);
            index.put(id + "-compat", List.of(), build.version().text(), compat, Optional.empty(), Optional.empty(), Optional.empty());
        }

        if (dryRun) {
            this.log.accept("Would update  " + this.settings.index() + " (" + index.ids().size() + " packs)");
            return;
        }

        this.storage.put(this.settings.index(), index.bytes(), "application/json");
        this.log.accept("Index         " + this.settings.index() + " now points " + id + " at " + build.version().text());
    }

    private IndexFile upload(final BuiltPack pack, final String contentType, final String folder, final boolean dryRun) throws IOException {
        String relative = this.config.pack().id() + "/" + pack.name();
        String key = folder.isEmpty() ? relative : folder + "/" + relative;
        if (dryRun) {
            this.log.accept("Would upload  " + key + " to " + this.storage.describe());
        } else {
            this.storage.put(key, pack.bytes(), contentType);
            this.log.accept("Uploaded      " + key);
        }

        return new IndexFile(relative, pack.sha1(), Optional.empty());
    }

    private String folder() {
        String index = this.settings.index();
        return index.contains("/") ? index.substring(0, index.lastIndexOf('/')) : "";
    }
}
