package dev.vertcode.kiln.geyser;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

import org.geysermc.event.subscribe.Subscribe;
import org.geysermc.geyser.api.event.lifecycle.GeyserDefineResourcePacksEvent;
import org.geysermc.geyser.api.extension.Extension;
import org.geysermc.geyser.api.pack.PackCodec;
import org.geysermc.geyser.api.pack.ResourcePack;
import org.geysermc.geyser.api.pack.option.PriorityOption;
import org.jspecify.annotations.NullMarked;

/**
 * Loads the Bedrock packs {@code kiln publish} uploaded into Geyser. When Geyser asks for its packs
 * (at start and on {@code /geyser reload}), the extension reads the index, downloads each Bedrock
 * pack it is told to load, checks its SHA-1 and registers it. A pack that cannot be downloaded falls
 * back to the copy from the last start.
 * <p>
 * Hyperion is optional. When its extension is installed, Kiln's packs sit below Hyperion's, so
 * Hyperion's model pack wins a file both have; nothing else changes.
 */
@NullMarked
public final class KilnExtension implements Extension {

    private static final String NO_INDEX = "No index set: put the URL of packs.json in %s and run /geyser reload";
    private static final String INDEX_FAILED = "Could not read the index at %s (%s); using the packs from the last start";
    private static final String DOWNLOAD_FAILED = "Could not download %s %s (%s); using the copy from the last start";
    private static final String NO_COPY = "Could not download %s and there is no copy from an earlier start, so Bedrock players go without it";
    private static final String LOADED = "Loaded %s %s for Bedrock players";
    private static final String HYPERION = "Hyperion's extension is installed: Kiln's packs sit below its model pack";

    private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).followRedirects(HttpClient.Redirect.NORMAL).build();

    /**
     * Hand Geyser the Bedrock packs.
     *
     * @param event the event
     */
    @Subscribe
    public void onDefinePacks(final GeyserDefineResourcePacksEvent event) {
        ExtensionSettings settings;
        try {
            settings = ExtensionSettings.load(this.dataFolder());
        } catch (final IOException exception) {
            this.logger().error("Could not read " + ExtensionSettings.FILE_NAME, exception);
            return;
        }

        PriorityOption priority = this.priority(settings);
        for (Path pack : this.packs(settings)) {
            event.register(ResourcePack.create(PackCodec.path(pack)), priority);
        }
    }

    private List<Path> packs(final ExtensionSettings settings) {
        List<Path> packs = new ArrayList<>();
        PackCache cache = new PackCache(this.dataFolder().resolve("cache"));
        if (settings.index().isEmpty()) {
            this.logger().warning(String.format(NO_INDEX, this.dataFolder().resolve(ExtensionSettings.FILE_NAME)));
            return packs;
        }

        IndexReader reader = new IndexReader(this.client, settings.timeout());
        URI location = IndexReader.location(settings.index());
        List<BedrockEntry> entries;
        try {
            entries = IndexReader.bedrockPacks(location, reader.fetch(location), settings.packs());
        } catch (final IOException | RuntimeException exception) {
            this.logger().warning(String.format(INDEX_FAILED, location, exception.getMessage()));
            for (String id : settings.packs()) {
                this.cached(cache, id).ifPresent(packs::add);
            }

            return packs;
        }

        for (BedrockEntry entry : entries) {
            this.load(reader, cache, entry).ifPresent(packs::add);
        }

        return packs;
    }

    private Optional<Path> load(final IndexReader reader, final PackCache cache, final BedrockEntry entry) {
        try {
            Optional<Path> exact = cache.exact(entry);
            Path file = exact.isPresent() ? exact.get() : cache.store(entry, reader.download(entry.location()));
            this.logger().info(String.format(LOADED, entry.id(), entry.version()));
            return Optional.of(file);
        } catch (final IOException exception) {
            this.logger().warning(String.format(DOWNLOAD_FAILED, entry.id(), entry.version(), exception.getMessage()));
            return this.cached(cache, entry.id());
        }
    }

    private Optional<Path> cached(final PackCache cache, final String id) {
        try {
            Optional<Path> newest = cache.newest(id);
            if (newest.isEmpty()) {
                this.logger().warning(String.format(NO_COPY, id));
            }

            return newest;
        } catch (final IOException exception) {
            this.logger().warning(String.format(NO_COPY, id));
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
