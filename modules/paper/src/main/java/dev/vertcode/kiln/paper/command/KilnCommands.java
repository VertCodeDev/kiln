package dev.vertcode.kiln.paper.command;

import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import dev.vertcode.kiln.common.JavaPack;
import dev.vertcode.kiln.paper.KilnPaperPlugin;
import dev.vertcode.kiln.paper.PackSender;
import dev.vertcode.kiln.paper.PackState;
import dev.vertcode.kiln.paper.PackSummary;
import dev.vertcode.kiln.paper.PlayerPack;
import dev.vertcode.kiln.paper.SendSettings;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.incendo.cloud.Command;
import org.incendo.cloud.bukkit.parser.PlayerParser;
import org.incendo.cloud.context.CommandContext;
import org.incendo.cloud.execution.ExecutionCoordinator;
import org.incendo.cloud.paper.PaperCommandManager;
import org.incendo.cloud.paper.util.sender.PaperSimpleSenderMapper;
import org.incendo.cloud.paper.util.sender.Source;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/**
 * The {@code /kiln} commands, built on Cloud, all behind {@code kiln.admin}:
 *
 * <ul>
 *     <li>{@code /kiln} lists them.</li>
 *     <li>{@code /kiln info} shows the pack this server sends and how it sends it.</li>
 *     <li>{@code /kiln players} sorts everybody online by how they stand with the pack.</li>
 *     <li>{@code /kiln player <player>} shows one player's pack.</li>
 *     <li>{@code /kiln push [player]} offers the pack to everybody who is behind, or to one player
 *     again from the start.</li>
 *     <li>{@code /kiln reload} reads the config and the index again.</li>
 * </ul>
 *
 * <p>A command only reads what the plugin remembers and sends chat, so it runs wherever it was
 * typed. Anything that touches a player hops to that player's own scheduler.
 */
@NullMarked
public final class KilnCommands {

    private static final String ROOT = "kiln";
    private static final String PERMISSION = "kiln.admin";
    private static final String PLAYER = "player";
    private static final MiniMessage MINI = MiniMessage.miniMessage();

    private static final String PREFIX = "<gray>[<gold>Kiln</gold>]</gray> ";
    private static final String HEADER = "<gold><bold><title></bold></gold>";
    private static final String ROW = "<gray><label>:</gray> <white><value></white>";
    private static final String HELP_ROW = "<gold>/kiln <usage></gold> <dark_gray>-</dark_gray> <gray><does></gray>";
    private static final String GROUP = "<color:<color>><label></color> <dark_gray>(<count>)</dark_gray><gray>:</gray> <white><names></white>";

    private static final String NO_PACK = "<red>The server sends no pack right now.</red> <gray>Check <white>index</white> and <white>pack</white> in config.yml, then run <white>/kiln reload</white>.</gray>";
    private static final String SENDING_OFF = "<red>Sending is switched off.</red> <gray>Set <white>send.enabled</white> to <white>true</white> in config.yml, then run <white>/kiln reload</white>.</gray>";
    private static final String NOBODY = "<gray>Nobody is online.</gray>";
    private static final String PUSHED = "<gray>Offering the current pack to <white><count></white> online player(s) who are behind.</gray>";
    private static final String RESENT = "<gray>Offering the pack to <white><player></white> again from the start.</gray>";
    private static final String RESENT_BEDROCK = "<gray><white><player></white> is a Bedrock player and gets the Bedrock pack from Geyser, so there is nothing to send.</gray>";
    private static final String RELOADING = "<gray>Reading the config and the index again...</gray>";
    private static final String NONE = "none";

    private final KilnPaperPlugin plugin;
    private final PackSender packs;

    /**
     * @param plugin the plugin, for its config, its counts and its reload
     * @param packs who wears which pack
     */
    public KilnCommands(final KilnPaperPlugin plugin, final PackSender packs) {
        this.plugin = plugin;
        this.packs = packs;
    }

    /**
     * Register every command. Call once, in {@code onEnable}.
     */
    public void register() {
        PaperCommandManager<Source> manager = PaperCommandManager
            .builder(PaperSimpleSenderMapper.simpleSenderMapper())
            .executionCoordinator(ExecutionCoordinator.simpleCoordinator())
            .buildOnEnable(this.plugin);

        Command.Builder<Source> root = manager.commandBuilder(ROOT).permission(PERMISSION);
        manager.command(root.handler(context -> this.help(sender(context))));
        manager.command(root.literal("help").handler(context -> this.help(sender(context))));
        manager.command(root.literal("info").handler(context -> this.info(sender(context))));
        manager.command(root.literal("players", "list").handler(context -> this.players(sender(context))));
        manager.command(root.literal("player", "check")
            .required(PLAYER, PlayerParser.playerParser())
            .handler(context -> this.player(sender(context), context.get(PLAYER))));
        manager.command(root.literal("push")
            .optional(PLAYER, PlayerParser.playerParser())
            .handler(context -> this.push(sender(context), context.<Player>optional(PLAYER).orElse(null))));
        manager.command(root.literal("reload").handler(context -> this.reload(sender(context))));
    }

    private void help(final CommandSender sender) {
        sender.sendMessage(line(HEADER, Placeholder.unparsed("title", "Kiln " + this.plugin.getPluginMeta().getVersion())));
        Map<String, String> commands = new LinkedHashMap<>();
        commands.put("info", "the pack this server sends");
        commands.put("players", "who has the pack and who does not");
        commands.put("player <player>", "one player's pack");
        commands.put("push [player]", "offer the pack to everybody behind, or to one player again");
        commands.put("reload", "read the config and the index again");
        for (Map.Entry<String, String> command : commands.entrySet()) {
            sender.sendMessage(line(HELP_ROW, Placeholder.unparsed("usage", command.getKey()), Placeholder.unparsed("does", command.getValue())));
        }
    }

    private void info(final CommandSender sender) {
        SendSettings settings = this.packs.settings();
        JavaPack pack = this.packs.current();
        sender.sendMessage(line(HEADER, Placeholder.unparsed("title", "Kiln pack")));
        if (pack == null) {
            sender.sendMessage(line(PREFIX + NO_PACK));
        } else {
            row(sender, "Pack", pack.id());
            row(sender, "Version", pack.version() + " (" + pack.shortHash() + ")");
            row(sender, "Download", pack.url().getHost() == null ? pack.url().toString() : pack.url().getHost());
            row(sender, "Compat build", this.packs.hasCompat() ? "yes, for clients that cannot load the normal one" : NONE);
        }

        row(sender, "Sending", settings.enabled() ? "on" : "off");
        row(sender, "Required", settings.required() ? "yes, a player without it is kicked" : "no, a player may decline it");
        row(sender, "Checks for a new build", settings.checkMinutes() > 0 ? "every " + settings.checkMinutes() + " minute(s)" : "only on /kiln reload");
        row(sender, "Last read", ago(this.plugin.lastRead()));
        row(sender, "Menus marked for Bedrock", String.valueOf(this.plugin.menuCount()));
        row(sender, "Icons as placeholders", String.valueOf(this.plugin.iconCount()));
    }

    private void players(final CommandSender sender) {
        if (!this.sending(sender)) {
            return;
        }

        Map<String, PlayerPack> online = new LinkedHashMap<>();
        for (Player player : this.plugin.getServer().getOnlinePlayers()) {
            online.put(player.getName(), this.packs.status(player));
        }

        if (online.isEmpty()) {
            sender.sendMessage(line(PREFIX + NOBODY));

            return;
        }

        PackSummary summary = PackSummary.of(online);
        sender.sendMessage(line(HEADER, Placeholder.unparsed("title", "Kiln players (" + summary.total() + " online)")));
        group(sender, "green", "Has the pack", summary.loaded());
        group(sender, "yellow", "On an older build", summary.behind());
        group(sender, "aqua", "Still loading", summary.pending());
        group(sender, "red", "Without the pack", summary.missing());
        group(sender, "gray", "Bedrock", summary.bedrock());
    }

    private void player(final CommandSender sender, final Player target) {
        PlayerPack status = this.packs.status(target);
        JavaPack pack = status.pack();
        sender.sendMessage(line(HEADER, Placeholder.unparsed("title", target.getName())));
        row(sender, "Pack", status.state().label());
        if (pack != null) {
            row(sender, "Build", pack.version() + " (" + pack.shortHash() + ")" + (status.current() ? ", the current one" : ", not the current one"));
        }

        if (status.compat()) {
            row(sender, "Compat build", "yes, their client could not load the normal one");
        }

        if (status.since() != null) {
            row(sender, "Since", ago(status.since()));
        }

        if (status.state() == PackState.DECLINED) {
            row(sender, "Fix", "they set Server Resource Packs to Enabled for this server and join again");
        } else if (status.state().missing()) {
            row(sender, "Fix", "they join again, or you run /kiln push " + target.getName());
        }
    }

    private void push(final CommandSender sender, final @Nullable Player target) {
        if (!this.sending(sender)) {
            return;
        }

        if (target == null) {
            sender.sendMessage(line(PREFIX + PUSHED, Placeholder.unparsed("count", String.valueOf(this.packs.push()))));

            return;
        }

        if (this.packs.status(target).state() == PackState.BEDROCK) {
            sender.sendMessage(line(PREFIX + RESENT_BEDROCK, Placeholder.unparsed("player", target.getName())));

            return;
        }

        target.getScheduler().run(this.plugin, task -> this.packs.resend(target), null);
        sender.sendMessage(line(PREFIX + RESENT, Placeholder.unparsed("player", target.getName())));
    }

    private void reload(final CommandSender sender) {
        sender.sendMessage(line(PREFIX + RELOADING));
        this.plugin.reload(sender);
    }

    /**
     * Tell the sender why there is nothing to show while no pack is sent.
     *
     * @return whether a pack is sent
     */
    private boolean sending(final CommandSender sender) {
        if (!this.packs.settings().enabled()) {
            sender.sendMessage(line(PREFIX + SENDING_OFF));

            return false;
        }

        if (this.packs.current() == null) {
            sender.sendMessage(line(PREFIX + NO_PACK));

            return false;
        }

        return true;
    }

    private static void row(final CommandSender sender, final String label, final String value) {
        sender.sendMessage(line(ROW, Placeholder.unparsed("label", label), Placeholder.unparsed("value", value)));
    }

    private static void group(final CommandSender sender, final String color, final String label, final List<String> names) {
        if (names.isEmpty()) {
            return;
        }

        sender.sendMessage(line(
            GROUP,
            Placeholder.parsed("color", color),
            Placeholder.unparsed("label", label),
            Placeholder.unparsed("count", String.valueOf(names.size())),
            Placeholder.unparsed("names", String.join(", ", names))
        ));
    }

    private static Component line(final String text, final TagResolver... placeholders) {
        return MINI.deserialize(text, placeholders);
    }

    private static CommandSender sender(final CommandContext<Source> context) {
        return context.sender().source();
    }

    /**
     * How long ago something was, in the one unit that fits: {@code 40 seconds ago}.
     *
     * @param when the moment, or {@code null} for never
     * @return the time since then in words
     */
    static String ago(final @Nullable Instant when) {
        if (when == null) {
            return "never";
        }

        long seconds = Math.max(0L, Duration.between(when, Instant.now()).getSeconds());
        if (seconds < 60L) {
            return seconds + " second(s) ago";
        }

        if (seconds < 3600L) {
            return seconds / 60L + " minute(s) ago";
        }

        return seconds / 3600L + " hour(s) ago";
    }
}
