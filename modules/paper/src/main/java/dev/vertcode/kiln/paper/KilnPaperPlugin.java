package dev.vertcode.kiln.paper;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.TimeUnit;

import com.github.retrooper.packetevents.PacketEvents;
import dev.vertcode.kiln.common.IndexEntry;
import dev.vertcode.kiln.common.IndexReader;
import dev.vertcode.kiln.common.JavaPack;
import dev.vertcode.kiln.common.KilnLog;
import dev.vertcode.kiln.common.PackCatalog;
import dev.vertcode.kiln.paper.command.KilnCommands;
import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import org.bukkit.command.CommandSender;
import org.bukkit.plugin.java.JavaPlugin;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/**
 * Kiln for Paper: sends players the Java pack Kiln published, and marks menu titles for Bedrock
 * players so the Bedrock pack draws their backgrounds. Both come from the index. {@code /kiln
 * reload} reads it again after a publish, and a timed check finds a publish by itself. The other
 * {@code /kiln} commands show the pack and who wears it (see {@code KilnCommands}). Works on
 * Paper, Folia and Canvas: a reload, config file included, runs on the async scheduler, one at a
 * time, and anything that touches a player on that player's own scheduler.
 *
 * <p>A reload downloads the index once. The menus and icons are downloaded only when their entry
 * in the index changed, and a timed check that finds the same index does nothing else. A new build
 * is offered to the players online a few at a time (see {@link Stagger}).
 */
@NullMarked
public final class KilnPaperPlugin extends JavaPlugin {

    private static final String CACHE_FILE = "index-cache.json";
    private static final String NOT_SET = "Set index and pack in config.yml, then run /kiln reload";
    private static final String LOADED = "Marking %d menu(s) of %s for Bedrock players";
    private static final String FAILED = "Could not read the menus of %s (%s); titles stay as they are";
    private static final String NO_JAVA_PACK = "The index has no Java pack %s, so none is sent";
    private static final String SENDING = "Sending %s %s (%s)";
    private static final String NEW_BUILD = "Found %s %s (%s), offering it to %d online player(s)";
    private static final String ICONS_LOADED = "Offering %d icon(s) of %s as placeholders";
    private static final String ICONS_FAILED = "Could not read the icons of %s (%s)";
    private static final String NO_INDEX = "the index could not be read";
    private static final String SPREAD = "Offering it to %d player(s) at a time, every %.1f second(s): the last gets it in %.0f second(s)";
    private static final String RELOADED = "Reload done in %d ms, off the server's threads";
    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(10L);
    private static final double TICKS_PER_SECOND = 20.0;

    private volatile MenuMarks marks = MenuMarks.NONE;
    private volatile Map<String, Icon> icons = Map.of();
    private volatile String iconFallback = "";
    private @Nullable IconExpansion expansion;
    private TitleListener listener = new TitleListener(() -> MenuMarks.NONE, new BedrockPlayers());
    private @Nullable PackSender sender;
    private @Nullable PackCatalog catalog;
    private volatile @Nullable ScheduledTask check;
    private volatile @Nullable Instant lastRead;
    private final HttpClient client = HttpClient.newBuilder().connectTimeout(CONNECT_TIMEOUT).followRedirects(HttpClient.Redirect.NORMAL).build();
    // One reload or timed check at a time, and only they touch the fields below.
    private final Object reading = new Object();
    private @Nullable String checkedIndex;
    private @Nullable IndexEntry menusFile;
    private @Nullable IndexEntry iconsFile;

    @Override
    public void onEnable() {
        this.saveDefaultConfig();
        BedrockPlayers bedrock = new BedrockPlayers();
        this.listener = new TitleListener(() -> this.marks, bedrock);
        PacketEvents.getAPI().getEventManager().registerListener(this.listener);

        KilnLog log = new KilnLog() {
            @Override
            public void info(final String message) {
                KilnPaperPlugin.this.getLogger().info(message);
            }

            @Override
            public void warn(final String message) {
                KilnPaperPlugin.this.getLogger().warning(message);
            }
        };
        this.catalog = new PackCatalog(this.getDataFolder().toPath().resolve(CACHE_FILE), log);
        this.sender = new PackSender(this, bedrock);
        this.getServer().getPluginManager().registerEvents(new PackListener(this.sender), this);
        new KilnCommands(this, this.sender).register();

        String index = this.getConfig().getString("index", "");
        String pack = this.getConfig().getString("pack", "");
        if (index != null && !index.isBlank() && pack != null) {
            // The copy on disk first, so the first joins get a pack even while the storage is down.
            this.catalog.loadCache(IndexReader.location(index));
            this.sender.use(this.catalog.index(), pack, SendSettings.read(this.getConfig()));
        }

        if (this.getServer().getPluginManager().isPluginEnabled("PlaceholderAPI")) {
            this.hookPlaceholders(bedrock);
        }

        this.reload(null);
    }

    /**
     * @return when the index was last read, or {@code null} when it never was
     */
    public @Nullable Instant lastRead() {
        return this.lastRead;
    }

    /**
     * @return how many menus are marked for Bedrock players
     */
    public int menuCount() {
        return this.marks.size();
    }

    /**
     * @return how many of the pack's icons are offered as placeholders
     */
    public int iconCount() {
        return this.icons.size();
    }

    @Override
    public void onDisable() {
        if (this.expansion != null) {
            this.expansion.unregister();
        }

        PacketEvents.getAPI().getEventManager().unregisterListener(this.listener);
        if (this.check != null) {
            this.check.cancel();
        }

        if (this.catalog != null) {
            this.catalog.close();
        }

        this.client.shutdownNow();
    }

    /**
     * Read the config and the index again, and tell whoever asked what was found. Returns at once:
     * the work, config file included, runs on the async scheduler, never on a tick thread.
     *
     * @param sender who asked, or {@code null} for nobody
     */
    public void reload(final @Nullable CommandSender sender) {
        this.getServer().getAsyncScheduler().runNow(this, task -> {
            synchronized (this.reading) {
                this.reloadNow(sender);
            }
        });
    }

    /**
     * The reload itself. Blocking: runs on the async scheduler, holding {@link #reading}.
     */
    private void reloadNow(final @Nullable CommandSender sender) {
        long started = System.nanoTime();
        this.reloadConfig();
        String index = this.getConfig().getString("index", "");
        String pack = this.getConfig().getString("pack", "");
        Duration timeout = Duration.ofSeconds(this.getConfig().getInt("timeout-seconds", 15));
        SendSettings settings = SendSettings.read(this.getConfig());
        if (index == null || index.isBlank() || pack == null || pack.isBlank()) {
            this.schedule("", "", timeout, SendSettings.OFF);
            this.getLogger().warning(NOT_SET);
            this.tell(sender, NOT_SET);
            return;
        }

        this.iconFallback = this.getConfig().getString("icons.fallback", "");
        this.schedule(index, pack, timeout, settings);
        this.read(index, pack, timeout, settings, sender);
        String done = String.format(RELOADED, TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - started));
        this.getLogger().info(done);
        this.tell(sender, done);
    }

    /**
     * Read the index, then the menus and icons when their entry changed, then hand the Java pack
     * to the sender. Blocking: runs on the async scheduler, holding {@link #reading}.
     *
     * @param sender who asked, or {@code null} for a timed check, which stays quiet when nothing
     *     changed
     */
    private void read(final String index, final String pack, final Duration timeout, final SendSettings settings, final @Nullable CommandSender sender) {
        PackCatalog packs = this.catalog;
        PackSender sending = this.sender;
        if (packs == null || sending == null) {
            return;
        }

        URI location = IndexReader.location(index);
        JavaPack before = sending.current();
        if (packs.refresh(location, timeout)) {
            this.lastRead = Instant.now();
        }

        sending.use(packs.index(), pack, settings);
        this.readExtras(location, packs.json(), pack, timeout, sender);
        this.offerPack(before, pack, settings, sender);
    }

    private void readExtras(final URI location, final @Nullable String json, final String pack, final Duration timeout, final @Nullable CommandSender sender) {
        if (json == null) {
            if (sender != null) {
                this.tell(sender, String.format(FAILED, pack, NO_INDEX));
                this.tell(sender, String.format(ICONS_FAILED, pack, NO_INDEX));
            }

            return;
        }

        // A timed check that read the same index has nothing new to look at.
        if (sender == null && json.equals(this.checkedIndex)) {
            return;
        }

        this.checkedIndex = json;
        IndexReader reader = new IndexReader(this.client, timeout);
        this.readMenus(location, json, pack, reader, sender);
        this.readIcons(location, json, pack, reader, sender);
    }

    private void readMenus(final URI location, final String json, final String pack, final IndexReader reader, final @Nullable CommandSender sender) {
        try {
            IndexEntry file = PackFile.find(location, json, pack, PackFile.MENUS, MenuLoader.NO_MENUS);
            if (!file.equals(this.menusFile)) {
                this.marks = new MenuLoader(reader).load(file);
                this.menusFile = file;
                this.getLogger().info(String.format(LOADED, this.marks.size(), pack));
            }

            this.tell(sender, String.format(LOADED, this.marks.size(), pack));
        } catch (final IOException | RuntimeException exception) {
            this.getLogger().warning(String.format(FAILED, pack, exception.getMessage()));
            this.tell(sender, String.format(FAILED, pack, exception.getMessage()));
        }
    }

    private void readIcons(final URI location, final String json, final String pack, final IndexReader reader, final @Nullable CommandSender sender) {
        try {
            IndexEntry file = PackFile.find(location, json, pack, PackFile.ICONS, IconLoader.NO_ICONS);
            if (!file.equals(this.iconsFile)) {
                this.icons = Map.copyOf(new IconLoader(reader).load(file));
                this.iconsFile = file;
                this.getLogger().info(String.format(ICONS_LOADED, this.icons.size(), pack));
            }

            this.tell(sender, String.format(ICONS_LOADED, this.icons.size(), pack));
        } catch (final IOException | RuntimeException exception) {
            this.getLogger().warning(String.format(ICONS_FAILED, pack, exception.getMessage()));
            this.tell(sender, String.format(ICONS_FAILED, pack, exception.getMessage()));
        }
    }

    /**
     * Register {@code %<identifier>_icon_<id>%} with PlaceholderAPI. Only called when it is
     * installed, so its classes are never loaded without it.
     */
    private void hookPlaceholders(final BedrockPlayers bedrock) {
        String identifier = this.getConfig().getString("icons.placeholder", "kiln");
        PackSender packs = this.sender;
        IconExpansion created = new IconExpansion(
            identifier == null || identifier.isBlank() ? "kiln" : identifier,
            this.getPluginMeta().getVersion(),
            () -> this.icons,
            player -> bedrock.is(player.getUniqueId()),
            player -> packs != null && packs.withoutPack(player),
            () -> this.iconFallback
        );
        if (created.register()) {
            this.expansion = created;
        }
    }

    /**
     * Say which build is sent, and offer a new one to the players online when it changed.
     */
    private void offerPack(final @Nullable JavaPack before, final String pack, final SendSettings settings, final @Nullable CommandSender sender) {
        PackSender sending = this.sender;
        if (sending == null || !settings.enabled()) {
            return;
        }

        JavaPack now = sending.current();
        if (now == null) {
            this.getLogger().warning(String.format(NO_JAVA_PACK, pack));
            this.tell(sender, String.format(NO_JAVA_PACK, pack));
            return;
        }

        boolean changed = before != null && !Objects.equals(before.sha1(), now.sha1());
        if (changed && settings.pushOnChange()) {
            int players = sending.push();
            this.getLogger().info(String.format(NEW_BUILD, now.id(), now.version(), now.shortHash(), players));
            this.tell(sender, String.format(NEW_BUILD, now.id(), now.version(), now.shortHash(), players));
            Stagger stagger = settings.push();
            if (players > stagger.batch() && stagger.intervalTicks() > 0L) {
                String spread = String.format(SPREAD, stagger.batch(), stagger.intervalTicks() / TICKS_PER_SECOND, stagger.span(players) / TICKS_PER_SECOND);
                this.getLogger().info(spread);
                this.tell(sender, spread);
            }
        } else if (before == null || changed || sender != null) {
            this.getLogger().info(String.format(SENDING, now.id(), now.version(), now.shortHash()));
            this.tell(sender, String.format(SENDING, now.id(), now.version(), now.shortHash()));
        }
    }

    /**
     * Look for a new publish every {@code send.check-minutes}, on the async scheduler. A check
     * waits for a reload that is running, and skips its work when the index did not change.
     */
    private void schedule(final String index, final String pack, final Duration timeout, final SendSettings settings) {
        ScheduledTask old = this.check;
        if (old != null) {
            old.cancel();
            this.check = null;
        }

        if (index.isBlank() || !settings.enabled() || settings.checkMinutes() <= 0) {
            return;
        }

        long minutes = settings.checkMinutes();
        this.check = this.getServer().getAsyncScheduler().runAtFixedRate(this, task -> {
            synchronized (this.reading) {
                this.read(index, pack, timeout, settings, null);
            }
        }, minutes, minutes, TimeUnit.MINUTES);
    }

    private void tell(final @Nullable CommandSender sender, final String message) {
        if (sender != null) {
            sender.sendMessage(message);
        }
    }
}
