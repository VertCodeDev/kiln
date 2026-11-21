package dev.vertcode.kiln.velocity;

import java.io.IOException;
import java.net.URI;
import java.nio.file.Path;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import com.google.inject.Inject;
import com.velocitypowered.api.command.CommandManager;
import com.velocitypowered.api.event.Subscribe;
import com.velocitypowered.api.event.proxy.ProxyInitializeEvent;
import com.velocitypowered.api.event.proxy.ProxyShutdownEvent;
import com.velocitypowered.api.plugin.annotation.DataDirectory;
import com.velocitypowered.api.proxy.ProxyServer;
import com.velocitypowered.api.scheduler.ScheduledTask;
import dev.vertcode.kiln.common.IndexReader;
import dev.vertcode.kiln.common.JavaPack;
import dev.vertcode.kiln.common.KilnLog;
import dev.vertcode.kiln.common.PackCatalog;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;

/**
 * Kiln for Velocity: reads the index {@code kiln publish} writes and hands every player the Java
 * pack of the server they are on. The index is read off the event threads on every reload and
 * timed check; a read that fails keeps the last good index, and the copy on disk covers a start
 * while the storage cannot be reached.
 */
@NullMarked
public final class KilnVelocityPlugin {

    private static final String CACHE_FILE = "index-cache.json";
    private static final String READER_THREAD = "kiln-pack-index";
    private static final String NO_INDEX = "index in config.yml is empty, no packs are sent";
    private static final String NEW_BUILD = "A new build of {} was published; offered it to {} player(s)";

    private final ProxyServer proxy;
    private final Logger logger;
    private final Path folder;
    private final Bedrock bedrock = new Bedrock();

    private volatile @Nullable ProxySettings settings;
    private @Nullable PackCatalog catalog;
    private @Nullable PackDelivery delivery;
    private @Nullable ScheduledTask check;

    /**
     * @param proxy the proxy
     * @param logger the plugin's logger
     * @param folder the plugin's data folder
     */
    @Inject
    public KilnVelocityPlugin(final ProxyServer proxy, final Logger logger, final @DataDirectory Path folder) {
        this.proxy = proxy;
        this.logger = logger;
        this.folder = folder;
    }

    @Subscribe
    public void onInitialize(final ProxyInitializeEvent event) throws IOException {
        this.settings = ProxySettings.load(this.folder);
        KilnLog log = new KilnLog() {
            @Override
            public void info(final String message) {
                KilnVelocityPlugin.this.logger.info(message);
            }

            @Override
            public void warn(final String message) {
                KilnVelocityPlugin.this.logger.warn(message);
            }
        };

        PackCatalog created = new PackCatalog(this.folder.resolve(CACHE_FILE), log);
        String index = this.settings().index();
        if (!index.isEmpty()) {
            // The copy on disk now, so the first joins already get a pack.
            created.loadCache(IndexReader.location(index));
        }

        this.catalog = created;
        this.delivery = new PackDelivery(this, this.proxy, created, new PackChoices(), this.bedrock, this::settings, this.logger);
        this.proxy.getEventManager().register(this, new ProxyListener(this.delivery));

        CommandManager commands = this.proxy.getCommandManager();
        commands.register(commands.metaBuilder("vkiln").plugin(this).build(), new KilnCommand(this));
        if (this.settings().packCommand()) {
            commands.register(commands.metaBuilder("pack").plugin(this).build(), new PackChoiceCommand(this));
        }

        this.refresh();
        this.schedule();
    }

    @Subscribe
    public void onShutdown(final ProxyShutdownEvent event) {
        if (this.check != null) {
            this.check.cancel();
        }

        if (this.catalog != null) {
            this.catalog.close();
        }
    }

    /**
     * Read {@code config.yml} and the index again.
     *
     * @return completes with whether the index was read; {@code false} keeps the last good one
     */
    public CompletableFuture<Boolean> reload() {
        try {
            this.settings = ProxySettings.load(this.folder);
        } catch (final IOException | RuntimeException exception) {
            this.logger.warn("config.yml could not be read ({}), keeping the old settings", exception.getMessage());
        }

        this.schedule();
        return this.refresh();
    }

    /**
     * @return the settings in use
     */
    public ProxySettings settings() {
        return Objects.requireNonNull(this.settings, "settings are read on start");
    }

    /**
     * @return the index in use
     */
    public PackCatalog catalog() {
        return Objects.requireNonNull(this.catalog, "the catalog is made on start");
    }

    /**
     * @return what hands players their packs
     */
    public PackDelivery delivery() {
        return Objects.requireNonNull(this.delivery, "the delivery is made on start");
    }

    /**
     * @return how Bedrock players are told apart
     */
    public Bedrock bedrock() {
        return this.bedrock;
    }

    /**
     * @return the proxy
     */
    public ProxyServer proxy() {
        return this.proxy;
    }

    /**
     * Read the index on a thread of its own, since the read waits on the network. A new build goes
     * to everyone online when {@code push-on-change} is on.
     */
    private CompletableFuture<Boolean> refresh() {
        ProxySettings current = this.settings();
        PackCatalog packs = this.catalog();
        if (current.index().isEmpty()) {
            this.logger.warn(NO_INDEX);
            return CompletableFuture.completedFuture(false);
        }

        URI location = IndexReader.location(current.index());
        CompletableFuture<Boolean> result = new CompletableFuture<>();
        Thread.ofVirtual().name(READER_THREAD).start(() -> {
            try {
                String before = fingerprint(packs);
                boolean read = packs.refresh(location, current.timeout());
                if (read && current.pushOnChange() && !before.isEmpty() && !before.equals(fingerprint(packs))) {
                    this.logger.info(NEW_BUILD, location, this.delivery().push());
                }

                result.complete(read);
            } catch (final RuntimeException exception) {
                result.completeExceptionally(exception);
            }
        });
        return result;
    }

    private void schedule() {
        if (this.check != null) {
            this.check.cancel();
            this.check = null;
        }

        long minutes = this.settings().checkMinutes();
        if (minutes > 0) {
            this.check = this.proxy.getScheduler().buildTask(this, this::refresh).delay(minutes, TimeUnit.MINUTES).repeat(minutes, TimeUnit.MINUTES).schedule();
        }
    }

    /**
     * @return every pack's hash in one string, to tell whether a read changed anything
     */
    private static String fingerprint(final PackCatalog packs) {
        StringBuilder text = new StringBuilder();
        for (JavaPack pack : packs.index().packs()) {
            text.append(pack.id()).append('=').append(pack.sha1()).append(';');
        }

        return text.toString();
    }
}
