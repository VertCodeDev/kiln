package dev.vertcode.kiln.geyser;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

import dev.vertcode.kiln.common.IndexEntry;
import dev.vertcode.kiln.common.IndexReader;
import dev.vertcode.kiln.common.PackCache;
import org.geysermc.event.subscribe.Subscribe;
import org.geysermc.geyser.api.event.lifecycle.GeyserDefineCustomItemsEvent;
import org.geysermc.geyser.api.event.lifecycle.GeyserDefineResourcePacksEvent;
import org.geysermc.geyser.api.extension.Extension;
import org.geysermc.geyser.api.pack.PackCodec;
import org.geysermc.geyser.api.pack.ResourcePack;
import org.geysermc.geyser.api.pack.option.PriorityOption;
import org.geysermc.geyser.api.util.Identifier;
import org.jspecify.annotations.NullMarked;

/**
 * Loads what {@code kiln publish} uploaded into Geyser: each pack's Bedrock pack and its custom
 * items. When Geyser asks (custom items at start, packs at start and on {@code /geyser reload}),
 * the extension reads the index, downloads each file it needs, checks its SHA-1 and registers it. A
 * file that cannot be downloaded falls back to the copy from the last start.
 * <p>
 * Hyperion is optional. When its extension is installed, Kiln's packs sit below Hyperion's, so
 * Hyperion's model pack wins a file both have; nothing else changes.
 */
@NullMarked
public final class KilnExtension implements Extension {

    private static final String PACK = ".mcpack";
    private static final String MAPPINGS = ".geyser.json";
    private static final String NO_INDEX = "No index set: put the URL of packs.json in %s and run /geyser reload";
    private static final String INDEX_FAILED = "Could not read the index at %s (%s); using the files from the last start";
    private static final String DOWNLOAD_FAILED = "Could not download %s of %s %s (%s); using the copy from the last start";
    private static final String NO_COPY = "Could not download %s of %s and there is no copy from an earlier start, so Bedrock players go without it";
    private static final String LOADED = "Loaded %s %s for Bedrock players";
    private static final String ITEMS = "Registered %d custom item(s) of %s";
    private static final String HYPERION = "Hyperion's extension is installed: Kiln's packs sit below its model pack";

    private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).followRedirects(HttpClient.Redirect.NORMAL).build();

    /**
     * Register every pack's custom items.
     *
     * @param event the event
     */
    @Subscribe
    public void onDefineItems(final GeyserDefineCustomItemsEvent event) {
        Optional<ExtensionSettings> settings = this.settings();
        if (settings.isEmpty()) {
            return;
        }

        for (Path file : this.files(settings.get(), "geyser", MAPPINGS)) {
            try {
                List<ItemMapping> mappings = ItemMappings.read(Files.readAllBytes(file));
                for (ItemMapping mapping : mappings) {
                    event.register(Identifier.of(mapping.javaItem()), mapping.definition());
                }

                this.logger().info(String.format(ITEMS, mappings.size(), file.getFileName()));
            } catch (final IOException | RuntimeException exception) {
                this.logger().error("Could not register the items in " + file.getFileName(), exception);
            }
        }
    }

    /**
     * Hand Geyser the Bedrock packs.
     *
     * @param event the event
     */
    @Subscribe
    public void onDefinePacks(final GeyserDefineResourcePacksEvent event) {
        Optional<ExtensionSettings> settings = this.settings();
        if (settings.isEmpty()) {
            return;
        }

        PriorityOption priority = this.priority(settings.get());
        for (Path pack : this.files(settings.get(), "bedrock", PACK)) {
            event.register(ResourcePack.create(PackCodec.path(pack)), priority);
        }
    }

    private Optional<ExtensionSettings> settings() {
        try {
            return Optional.of(ExtensionSettings.load(this.dataFolder()));
        } catch (final IOException exception) {
            this.logger().error("Could not read " + ExtensionSettings.FILE_NAME, exception);
            return Optional.empty();
        }
    }

    private List<Path> files(final ExtensionSettings settings, final String kind, final String suffix) {
        List<Path> files = new ArrayList<>();
        PackCache cache = new PackCache(this.dataFolder().resolve("cache"));
        if (settings.index().isEmpty()) {
            this.logger().warning(String.format(NO_INDEX, this.dataFolder().resolve(ExtensionSettings.FILE_NAME)));
            return files;
        }

        IndexReader reader = new IndexReader(this.client, settings.timeout());
        URI location = IndexReader.location(settings.index());
        List<IndexEntry> entries;
        try {
            entries = IndexReader.files(location, reader.fetch(location), settings.packs(), kind, suffix);
        } catch (final IOException | RuntimeException exception) {
            this.logger().warning(String.format(INDEX_FAILED, location, exception.getMessage()));
            for (String id : settings.packs()) {
                this.cached(cache, id, kind, suffix).ifPresent(files::add);
            }

            return files;
        }

        for (IndexEntry entry : entries) {
            this.load(reader, cache, entry, kind).ifPresent(files::add);
        }

        return files;
    }

    private Optional<Path> load(final IndexReader reader, final PackCache cache, final IndexEntry entry, final String kind) {
        try {
            Optional<Path> exact = cache.exact(entry);
            Path file = exact.isPresent() ? exact.get() : cache.store(entry, reader.download(entry.location()));
            if (PACK.equals(entry.suffix())) {
                this.logger().info(String.format(LOADED, entry.id(), entry.version()));
            }

            return Optional.of(file);
        } catch (final IOException exception) {
            this.logger().warning(String.format(DOWNLOAD_FAILED, kind, entry.id(), entry.version(), exception.getMessage()));
            return this.cached(cache, entry.id(), kind, entry.suffix());
        }
    }

    private Optional<Path> cached(final PackCache cache, final String id, final String kind, final String suffix) {
        try {
            Optional<Path> newest = cache.newest(id, suffix);
            if (newest.isEmpty()) {
                this.logger().warning(String.format(NO_COPY, kind, id));
            }

            return newest;
        } catch (final IOException exception) {
            this.logger().warning(String.format(NO_COPY, kind, id));
            return Optional.empty();
        }
    }

    private PriorityOption priority(final ExtensionSettings settings) {
        if (settings.priority().isPresent()) {
            return switch (settings.priority().get().toLowerCase(Locale.ROOT)) {
                case "highest" -> PriorityOption.HIGHEST;
                case "high" -> PriorityOption.HIGH;
                case "low" -> PriorityOption.LOW;
                case "lowest" -> PriorityOption.LOWEST;
                default -> PriorityOption.NORMAL;
            };
        }

        if (this.extensionManager().extension("hyperion") != null) {
            this.logger().info(HYPERION);
            return PriorityOption.LOW;
        }

        return PriorityOption.NORMAL;
    }
}
