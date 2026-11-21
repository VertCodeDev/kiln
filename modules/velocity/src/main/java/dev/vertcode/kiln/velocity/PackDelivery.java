package dev.vertcode.kiln.velocity;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

import com.velocitypowered.api.event.player.PlayerResourcePackStatusEvent;
import com.velocitypowered.api.network.ProtocolVersion;
import com.velocitypowered.api.proxy.Player;
import com.velocitypowered.api.proxy.ProxyServer;
import com.velocitypowered.api.proxy.player.ResourcePackInfo;
import dev.vertcode.kiln.common.JavaPack;
import dev.vertcode.kiln.common.PackCatalog;
import dev.vertcode.kiln.common.PackIndex;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;

/**
 * Hands each player the pack of the server they are on and remembers what their client loaded, so
 * moving between two servers that wear the same build costs nothing, and moving to a server with
 * another pack, or none, takes the old one off first. A pack the client is still downloading counts
 * as on: a join that passes through one server on its way to another must not leave the client
 * with two packs. A Bedrock player is never offered one: Geyser cannot wear a Java pack.
 *
 * <p>A player on the compat build ({@link PackChoices}) gets the server's compat build instead, when
 * the index has one. A client that answers that it could not load the full pack is moved to the
 * compat build at once and keeps it for the session, unless they pick the full one again.
 *
 * <p>Called from Velocity's event threads and the command thread at once; the maps are concurrent
 * and keyed by player id, never by a cached player.
 */
@NullMarked
public final class PackDelivery {

    private static final String OFFERED = "Offered {} {} to {} on {}";
    private static final String REMOVED = "Removed {} {} from {} ({})";
    private static final String ANSWERED = "{} answered {} for {} {}";
    private static final String NOT_OURS = "{} answered {} for pack {}, which Kiln did not offer";
    private static final String RESENT = "Offered {} {} to {} again, try {}: the client never answered";
    private static final String KEPT = "{} could not reload {} {}, kept on without it";
    private static final String TO_COMPAT = "{} could not load {} {}, moved to {} {}";
    private static final String STILL_LOADING = "still loading";
    private static final String NO_PACK_HERE = "no pack on this server";
    private static final String OTHER_PACK = "the server wears another pack";

    private final Object plugin;
    private final ProxyServer proxy;
    private final PackCatalog catalog;
    private final PackChoices choices;
    private final Bedrock bedrock;
    private final Supplier<ProxySettings> settings;
    private final Logger logger;

    // What the client confirmed it loaded, and what it was offered and has not answered yet.
    private final Map<UUID, JavaPack> worn = new ConcurrentHashMap<>();
    private final Map<UUID, JavaPack> offered = new ConcurrentHashMap<>();
    // The offers no answer of any kind has come back for yet: their client may never have shown them.
    private final Map<UUID, JavaPack> unheard = new ConcurrentHashMap<>();

    /**
     * @param plugin the plugin instance, whose scheduler times the offers
     * @param proxy the proxy
     * @param catalog the index packs are looked up in
     * @param choices who gets the compat build
     * @param bedrock tells Bedrock players apart
     * @param settings the current settings
     * @param logger the plugin's logger
     */
    public PackDelivery(
        final Object plugin,
        final ProxyServer proxy,
        final PackCatalog catalog,
        final PackChoices choices,
        final Bedrock bedrock,
        final Supplier<ProxySettings> settings,
        final Logger logger
    ) {
        this.plugin = plugin;
        this.proxy = proxy;
        this.catalog = catalog;
        this.choices = choices;
        this.bedrock = bedrock;
        this.settings = settings;
        this.logger = logger;
    }

    /**
     * Offer a player the pack of the server they just landed on, a few seconds from now, when their
     * client has its world up. A player who moved on meanwhile is left to that server's own offer.
     *
     * @param player the player
     * @param joined the server they just finished joining
     */
    public void offerLater(final Player player, final String joined) {
        long delay = this.settings.get().offerDelaySeconds();
        this.proxy.getScheduler().buildTask(this.plugin, () -> {
            String now = this.serverOf(player);
            if (player.isActive() && joined.equals(now)) {
                this.offer(player, joined);
            }
        }).delay(delay, TimeUnit.SECONDS).schedule();
    }

    /**
     * Bring a player's client in line with the server they are on: offer its pack when the client
     * wears or is loading another build, take the old pack off when the server has none.
     *
     * @param player the player, connected to a server
     * @param joined the server they just finished joining, or {@code null} for the one they are on
     * @return whether a pack was offered
     */
    public boolean offer(final Player player, final @Nullable String joined) {
        UUID playerId = player.getUniqueId();
        String server = joined != null ? joined : this.serverOf(player);
        if (server == null || this.bedrock.is(player)) {
            return false;
        }

        JavaPack wanted = this.wanted(playerId, server);
        JavaPack current = this.worn.get(playerId);
        JavaPack pending = this.offered.get(playerId);
        if (wanted == null) {
            this.takeOff(player, current, this.worn, NO_PACK_HERE);
            this.takeOff(player, pending, this.offered, NO_PACK_HERE);
            return false;
        }

        if (sameBuild(wanted, current) || sameBuild(wanted, pending)) {
            return false;
        }

        // The proxy keeps its own list of what a client wears, and refuses the same pack twice.
        if (applied(player, wanted)) {
            this.worn.put(playerId, wanted);
            return false;
        }

        this.takeOff(player, current, this.worn, OTHER_PACK);
        this.takeOff(player, pending, this.offered, OTHER_PACK);
        this.offered.put(playerId, wanted);
        this.unheard.put(playerId, wanted);
        player.sendResourcePackOffer(this.info(wanted));
        this.debug(OFFERED, wanted.id(), wanted.version(), player.getUsername(), server);
        this.watch(player, wanted, 1);
        return true;
    }

    /**
     * Put a player on the full or the compat build and hand them that one now.
     *
     * @param player the player
     * @param compat whether they get the compat build
     * @return whether a pack was offered
     */
    public boolean choose(final Player player, final boolean compat) {
        this.choices.set(player.getUniqueId(), compat);
        return this.offer(player, null);
    }

    /**
     * @param player a player
     * @return whether they get the compat build
     */
    public boolean isCompat(final Player player) {
        return this.choices.isCompat(player.getUniqueId());
    }

    /**
     * @param player a player
     * @return whether the server they are on wears a pack
     */
    public boolean hasPack(final Player player) {
        String server = this.serverOf(player);
        return server != null && this.catalog.index().forServer(server).isPresent();
    }

    /**
     * Offer the current pack to everybody online whose client is behind, after a reload.
     *
     * @return how many players were offered a pack
     */
    public int push() {
        int offers = 0;
        for (Player player : this.proxy.getAllPlayers()) {
            if (this.offer(player, null)) {
                offers++;
            }
        }

        return offers;
    }

    /**
     * Record how a client answered an offer, and remove the player when a required pack was
     * declined or never arrived. A client that downloaded the pack but failed to reload stays:
     * that is its own graphics or mods failing, and kicking would only send it round the same loop
     * on every join. Packs a backend sent, and packs Kiln already took off again, are left alone.
     *
     * @param event the client's answer
     */
    public void answer(final PlayerResourcePackStatusEvent event) {
        PlayerResourcePackStatusEvent.Status status = event.getStatus();
        Player player = event.getPlayer();

        // Any answer at all means the client has the offer in front of it.
        JavaPack awaited = this.unheard.get(player.getUniqueId());
        if (awaited != null && awaited.clientId().equals(event.getPackId())) {
            this.unheard.remove(player.getUniqueId(), awaited);
        }

        if (status.isIntermediate()) {
            return;
        }

        JavaPack pending = this.offered.get(player.getUniqueId());
        if (pending == null || !pending.clientId().equals(event.getPackId())) {
            this.debug(NOT_OURS, player.getUsername(), status, event.getPackId());
            return;
        }

        this.debug(ANSWERED, player.getUsername(), status, pending.id(), pending.version());
        this.offered.remove(player.getUniqueId(), pending);
        if (status == PlayerResourcePackStatusEvent.Status.SUCCESSFUL) {
            this.worn.put(player.getUniqueId(), pending);
            return;
        }

        // A client that could not load the full pack gets the compat build instead and keeps it.
        if (status == PlayerResourcePackStatusEvent.Status.FAILED_RELOAD && this.toCompat(player, pending)) {
            return;
        }

        ProxySettings current = this.settings.get();
        if (!current.required()) {
            return;
        }

        if (status == PlayerResourcePackStatusEvent.Status.FAILED_RELOAD || status == PlayerResourcePackStatusEvent.Status.DISCARDED) {
            this.debug(KEPT, player.getUsername(), pending.id(), pending.version());
            return;
        }

        // Velocity kicks a declined pack with the vanilla line on a client before 1.17, and refuses
        // the override on anything newer, where it kicks nobody itself.
        if (player.getProtocolVersion().lessThan(ProtocolVersion.MINECRAFT_1_17)) {
            event.setOverwriteKick(true);
        }

        boolean declined = status == PlayerResourcePackStatusEvent.Status.DECLINED;
        player.disconnect(current.message(declined ? "declined" : "failed"));
    }

    /**
     * Forget a player who left: a new session starts with a client that wears nothing. A second
     * login turned away because the player is already online leaves under the same id, and takes
     * nothing with it.
     *
     * @param left the connection that closed
     */
    public void forget(final Player left) {
        UUID playerId = left.getUniqueId();
        Player online = this.proxy.getPlayer(playerId).orElse(null);
        if (online != null && online != left && online.isActive()) {
            return;
        }

        this.worn.remove(playerId);
        this.offered.remove(playerId);
        this.unheard.remove(playerId);
        this.choices.forget(playerId);
    }

    private @Nullable JavaPack wanted(final UUID playerId, final String server) {
        PackIndex index = this.catalog.index();
        JavaPack pack = index.forServer(server).orElse(null);
        if (pack == null || !this.choices.isCompat(playerId)) {
            return pack;
        }

        return index.compatOf(pack).orElse(pack);
    }

    /**
     * Look again after a while: an offer the client said nothing about at all, not even that it
     * was accepted, never reached a screen, so it is sent once more.
     */
    private void watch(final Player player, final JavaPack pack, final int tries) {
        ProxySettings current = this.settings.get();
        this.proxy.getScheduler().buildTask(this.plugin, () -> {
            UUID playerId = player.getUniqueId();
            if (!player.isActive() || this.unheard.get(playerId) != pack || this.offered.get(playerId) != pack) {
                return;
            }

            if (tries > current.retries()) {
                return;
            }

            if (applied(player, pack)) {
                this.unheard.remove(playerId, pack);
                this.offered.remove(playerId, pack);
                this.worn.put(playerId, pack);
                return;
            }

            player.sendResourcePackOffer(this.info(pack));
            this.debug(RESENT, pack.id(), pack.version(), player.getUsername(), tries);
            this.watch(player, pack, tries + 1);
        }).delay(current.retrySeconds(), TimeUnit.SECONDS).schedule();
    }

    private boolean toCompat(final Player player, final JavaPack failed) {
        JavaPack compat = this.catalog.index().compatOf(failed).orElse(null);
        if (compat == null) {
            return false;
        }

        // The client still lists the pack it could not load and would trip over it again.
        player.removeResourcePacks(failed.clientId());
        this.choices.set(player.getUniqueId(), true);
        this.logger.info(TO_COMPAT, player.getUsername(), failed.id(), failed.version(), compat.id(), compat.version());
        player.sendMessage(this.settings.get().message("to-compat"));
        this.offer(player, null);
        return true;
    }

    private ResourcePackInfo info(final JavaPack pack) {
        ProxySettings current = this.settings.get();
        return this.proxy.createResourcePackBuilder(pack.url().toString())
            .setId(pack.clientId())
            .setHash(pack.hash())
            .setPrompt(current.message("prompt"))
            .setShouldForce(current.required())
            .build();
    }

    private void takeOff(final Player player, final @Nullable JavaPack pack, final Map<UUID, JavaPack> from, final String reason) {
        if (pack == null) {
            return;
        }

        from.remove(player.getUniqueId(), pack);
        player.removeResourcePacks(pack.clientId());
        this.debug(REMOVED, pack.id(), pack.version(), player.getUsername(), from == this.offered ? STILL_LOADING + ", " + reason : reason);
    }

    private @Nullable String serverOf(final Player player) {
        return player.getCurrentServer().map(connection -> connection.getServerInfo().getName()).orElse(null);
    }

    private void debug(final String format, final Object... arguments) {
        if (this.settings.get().debug()) {
            this.logger.info(format, arguments);
        }
    }

    private static boolean applied(final Player player, final JavaPack pack) {
        UUID clientId = pack.clientId();
        for (ResourcePackInfo worn : player.getAppliedResourcePacks()) {
            if (clientId.equals(worn.getId())) {
                return true;
            }
        }

        return false;
    }

    private static boolean sameBuild(final JavaPack wanted, final @Nullable JavaPack other) {
        return other != null && other.sha1().equals(wanted.sha1());
    }
}
