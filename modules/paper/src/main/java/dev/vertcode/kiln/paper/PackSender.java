package dev.vertcode.kiln.paper;

import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import dev.vertcode.kiln.common.JavaPack;
import dev.vertcode.kiln.common.PackIndex;
import net.kyori.adventure.resource.ResourcePackInfo;
import net.kyori.adventure.resource.ResourcePackRequest;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerResourcePackStatusEvent;
import org.bukkit.plugin.Plugin;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/**
 * Sends each player this server's Java pack and remembers what their client loaded, so a new
 * build reaches everyone online and the same build is never sent twice. The pack goes out under an
 * id that follows its hash, next to any other plugin's pack, never in place of it. Bedrock players
 * are never offered one: Geyser cannot wear a Java pack.
 *
 * <p>A client that downloaded the pack but could not load it gets the compat build instead, when
 * the index has one, for the rest of its session.
 *
 * <p>Called from every region's thread at once on Folia and Canvas: the maps are concurrent and
 * keyed by player id, and anything that touches a player runs on that player's own scheduler.
 */
@NullMarked
public final class PackSender {

    private static final long TICKS_PER_SECOND = 20L;
    private static final String TO_COMPAT = "%s could not load %s %s, sending %s instead";

    private final Plugin plugin;
    private final BedrockPlayers bedrock;

    // What the client confirmed it loaded, and what it was offered and has not answered yet.
    private final Map<UUID, JavaPack> worn = new ConcurrentHashMap<>();
    private final Map<UUID, JavaPack> offered = new ConcurrentHashMap<>();
    private final Set<UUID> compat = ConcurrentHashMap.newKeySet();

    private volatile PackIndex index = PackIndex.EMPTY;
    private volatile String packId = "";
    private volatile SendSettings settings = SendSettings.OFF;

    /**
     * @param plugin the plugin, whose schedulers time the offers
     * @param bedrock tells Bedrock players apart
     */
    public PackSender(final Plugin plugin, final BedrockPlayers bedrock) {
        this.plugin = plugin;
        this.bedrock = bedrock;
    }

    /**
     * Use a new index, pack or settings for every offer from now on.
     *
     * @param index the index packs are looked up in
     * @param packId the pack this server wears
     * @param settings how to send it
     */
    public void use(final PackIndex index, final String packId, final SendSettings settings) {
        this.index = index;
        this.packId = packId;
        this.settings = settings;
    }

    /**
     * @return the build this server sends now, or {@code null} when it sends none
     */
    public @Nullable JavaPack current() {
        return this.index.pack(this.packId).orElse(null);
    }

    /**
     * @param player a player
     * @return whether this server sends a pack and the player's client has not loaded it
     */
    public boolean withoutPack(final Player player) {
        return this.settings.enabled() && this.current() != null && !this.worn.containsKey(player.getUniqueId());
    }

    /**
     * Offer a player the pack a few seconds from now, when their world is up.
     *
     * @param player a player who just joined
     */
    public void offerLater(final Player player) {
        long delay = Math.max(1L, this.settings.delaySeconds() * TICKS_PER_SECOND);
        player.getScheduler().runDelayed(this.plugin, task -> this.offer(player), null, delay);
    }

    /**
     * Offer the current build to everybody online whose client is behind.
     *
     * @return how many players are online to look at
     */
    public int push() {
        int players = 0;
        for (Player player : this.plugin.getServer().getOnlinePlayers()) {
            player.getScheduler().run(this.plugin, task -> this.offer(player), null);
            players++;
        }

        return players;
    }

    /**
     * Bring a player's client in line with this server: offer the pack when it wears or is loading
     * another build, take the old one off when the server sends none. Runs on the player's thread.
     *
     * @param player the player
     * @return whether a pack was offered
     */
    public boolean offer(final Player player) {
        UUID playerId = player.getUniqueId();
        if (!player.isOnline() || this.bedrock.is(playerId)) {
            return false;
        }

        JavaPack wanted = this.settings.enabled() ? this.wanted(playerId) : null;
        JavaPack current = this.worn.get(playerId);
        JavaPack pending = this.offered.get(playerId);
        if (wanted == null) {
            this.takeOff(player, current, this.worn);
            this.takeOff(player, pending, this.offered);
            return false;
        }

        if (sameBuild(wanted, current) || sameBuild(wanted, pending)) {
            return false;
        }

        this.takeOff(player, current, this.worn);
        this.takeOff(player, pending, this.offered);
        this.offered.put(playerId, wanted);
        player.sendResourcePacks(this.request(wanted));
        return true;
    }

    /**
     * Record how a client answered, and kick a player who declined a required pack or could not
     * download it. A client that downloaded it but could not reload stays: that is its own
     * graphics or mods failing, and kicking would send it round the same loop on every join.
     *
     * @param event the client's answer
     */
    public void answer(final PlayerResourcePackStatusEvent event) {
        Player player = event.getPlayer();
        UUID playerId = player.getUniqueId();
        PlayerResourcePackStatusEvent.Status status = event.getStatus();
        JavaPack pending = this.offered.get(playerId);
        if (pending == null || !pending.clientId().equals(event.getID()) || isIntermediate(status)) {
            return;
        }

        this.offered.remove(playerId, pending);
        switch (status) {
            case SUCCESSFULLY_LOADED -> this.worn.put(playerId, pending);
            case FAILED_RELOAD -> this.toCompat(player, pending);
            case DECLINED -> this.kickIfRequired(player, this.settings.declined());
            case FAILED_DOWNLOAD, INVALID_URL -> this.kickIfRequired(player, this.settings.failed());
            default -> {
                // DISCARDED: the client dropped it, nothing to do.
            }
        }
    }

    /**
     * Forget a player who left: a new session starts with a client that wears nothing.
     *
     * @param playerId the player
     */
    public void forget(final UUID playerId) {
        this.worn.remove(playerId);
        this.offered.remove(playerId);
        this.compat.remove(playerId);
    }

    private @Nullable JavaPack wanted(final UUID playerId) {
        JavaPack pack = this.current();
        if (pack == null || !this.compat.contains(playerId)) {
            return pack;
        }

        return this.index.compatOf(pack).orElse(pack);
    }

    private ResourcePackRequest request(final JavaPack pack) {
        ResourcePackInfo info = ResourcePackInfo.resourcePackInfo(pack.clientId(), pack.url(), pack.sha1());
        return ResourcePackRequest.resourcePackRequest()
            .packs(info)
            .required(this.settings.required())
            .prompt(this.settings.prompt())
            .replace(false)
            .build();
    }

    private void toCompat(final Player player, final JavaPack failed) {
        JavaPack fallback = this.index.compatOf(failed).orElse(null);
        if (fallback == null) {
            return;
        }

        // The client still lists the pack it could not load and would trip over it again.
        player.removeResourcePacks(failed.clientId());
        this.compat.add(player.getUniqueId());
        this.plugin.getLogger().info(String.format(TO_COMPAT, player.getName(), failed.id(), failed.version(), fallback.id()));
        player.getScheduler().run(this.plugin, task -> this.offer(player), null);
    }

    private void kickIfRequired(final Player player, final Component message) {
        if (this.settings.required()) {
            player.getScheduler().run(this.plugin, task -> player.kick(message), null);
        }
    }

    private void takeOff(final Player player, final @Nullable JavaPack pack, final Map<UUID, JavaPack> from) {
        if (pack == null) {
            return;
        }

        from.remove(player.getUniqueId(), pack);
        player.removeResourcePacks(pack.clientId());
    }

    private static boolean isIntermediate(final PlayerResourcePackStatusEvent.Status status) {
        return status == PlayerResourcePackStatusEvent.Status.ACCEPTED || status == PlayerResourcePackStatusEvent.Status.DOWNLOADED;
    }

    private static boolean sameBuild(final JavaPack wanted, final @Nullable JavaPack other) {
        return other != null && other.sha1().equals(wanted.sha1());
    }
}
