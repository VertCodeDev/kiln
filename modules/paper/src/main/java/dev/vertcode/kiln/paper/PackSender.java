package dev.vertcode.kiln.paper;

import java.time.Instant;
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
    // The last thing each client told the server about the pack, for the /kiln commands.
    private final Map<UUID, Answer> answers = new ConcurrentHashMap<>();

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
     * @return how the pack is sent right now
     */
    public SendSettings settings() {
        return this.settings;
    }

    /**
     * @return whether the index has a compat build of the pack this server sends, for clients
     *     that cannot load the normal one
     */
    public boolean hasCompat() {
        JavaPack pack = this.current();

        return pack != null && this.index.compatOf(pack).isPresent();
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
     * Say what the server knows about a player's pack right now.
     *
     * @param player an online player
     * @return their state, the build it is about and since when
     */
    public PlayerPack status(final Player player) {
        UUID playerId = player.getUniqueId();
        boolean onCompat = this.compat.contains(playerId);
        if (this.bedrock.is(playerId)) {
            return new PlayerPack(PackState.BEDROCK, null, false, false, null);
        }

        JavaPack sent = this.current();
        if (!this.settings.enabled() || sent == null) {
            return new PlayerPack(PackState.OFF, null, false, onCompat, null);
        }

        Answer answer = this.answers.get(playerId);
        if (answer == null) {
            return new PlayerPack(PackState.WAITING, null, false, onCompat, null);
        }

        JavaPack wanted = this.wanted(playerId);
        return new PlayerPack(answer.state(), answer.pack(), sameBuild(wanted == null ? sent : wanted, answer.pack()), onCompat, answer.at());
    }

    /**
     * Offer a player the pack again from the start, whatever their client said before: it takes
     * off what they wear and sends the prompt again. Runs on the player's thread.
     *
     * @param player the player
     * @return whether a pack was offered
     */
    public boolean resend(final Player player) {
        UUID playerId = player.getUniqueId();
        this.takeOff(player, this.worn.get(playerId), this.worn);
        this.takeOff(player, this.offered.get(playerId), this.offered);
        this.answers.remove(playerId);

        return this.offer(player);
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
     * Offer the current build to everybody online whose client is behind, a few players at a time
     * as {@code send.push} says, so their clients do not all download and reload it in the same
     * tick. Safe from any thread: each offer runs on its player's own scheduler, and checks again
     * there whether the player still needs it.
     *
     * @return how many players are offered the build
     */
    public int push() {
        Stagger stagger = this.settings.push();
        int position = 0;
        for (Player player : this.plugin.getServer().getOnlinePlayers()) {
            if (!this.behind(player.getUniqueId())) {
                continue;
            }

            long delay = stagger.delay(position);
            if (delay <= 0L) {
                player.getScheduler().run(this.plugin, task -> this.offer(player), null);
            } else {
                player.getScheduler().runDelayed(this.plugin, task -> this.offer(player), null, delay);
            }

            position++;
        }

        return position;
    }

    /**
     * @param playerId an online player
     * @return whether an offer would change anything for them: a Java player who neither wears
     *     nor was offered the build they should have, or who still wears one when none is sent
     */
    private boolean behind(final UUID playerId) {
        if (this.bedrock.is(playerId)) {
            return false;
        }

        JavaPack wanted = this.settings.enabled() ? this.wanted(playerId) : null;
        if (wanted == null) {
            return this.worn.containsKey(playerId) || this.offered.containsKey(playerId);
        }

        return !sameBuild(wanted, this.worn.get(playerId)) && !sameBuild(wanted, this.offered.get(playerId));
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
        this.note(playerId, PackState.OFFERED, wanted);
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
        if (pending == null || !pending.clientId().equals(event.getID())) {
            return;
        }

        if (isIntermediate(status)) {
            this.note(playerId, status == PlayerResourcePackStatusEvent.Status.ACCEPTED ? PackState.ACCEPTED : PackState.DOWNLOADED, pending);
            return;
        }

        this.offered.remove(playerId, pending);
        switch (status) {
            case SUCCESSFULLY_LOADED -> {
                this.worn.put(playerId, pending);
                this.note(playerId, PackState.LOADED, pending);
            }
            case FAILED_RELOAD -> {
                this.note(playerId, PackState.FAILED_RELOAD, pending);
                this.toCompat(player, pending);
            }
            case DECLINED -> {
                this.note(playerId, PackState.DECLINED, pending);
                this.kickIfRequired(player, this.settings.declined());
            }
            case FAILED_DOWNLOAD, INVALID_URL -> {
                this.note(playerId, PackState.FAILED_DOWNLOAD, pending);
                this.kickIfRequired(player, this.settings.failed());
            }
            default -> this.note(playerId, PackState.DISCARDED, pending);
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
        this.answers.remove(playerId);
    }

    private void note(final UUID playerId, final PackState state, final JavaPack pack) {
        this.answers.put(playerId, new Answer(state, pack, Instant.now()));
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

    /**
     * The last thing a client told the server about a build.
     *
     * @param state where the client got to
     * @param pack the build it was about
     * @param at when it said so
     */
    private record Answer(PackState state, JavaPack pack, Instant at) {
    }
}
