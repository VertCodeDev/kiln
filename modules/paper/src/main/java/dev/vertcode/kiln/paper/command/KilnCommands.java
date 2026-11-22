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
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.incendo.cloud.Command;
import org.incendo.cloud.bukkit.parser.PlayerParser;
import org.incendo.cloud.context.CommandContext;
import org.incendo.cloud.description.Description;
import org.incendo.cloud.execution.ExecutionCoordinator;
import org.incendo.cloud.minecraft.extras.MinecraftHelp;
import org.incendo.cloud.paper.PaperCommandManager;
import org.incendo.cloud.paper.util.sender.PaperSimpleSenderMapper;
import org.incendo.cloud.paper.util.sender.Source;
import org.incendo.cloud.parser.standard.StringParser;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/**
 * The {@code /kiln} commands, built on Cloud, all behind {@code kiln.admin}:
 *
 * <ul>
 *     <li>{@code /kiln} and {@code /kiln help [query]} open the paged help menu, the same one
 *     Hyperion has, in Kiln's own color.</li>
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
    private static final String QUERY = "query";
    private static final MiniMessage MINI = MiniMessage.miniMessage();

    // Kiln's colors: a warm orange where Hyperion, its sister plugin, is violet. The help menu and
    // every line of every command use the same five.
    private static final TextColor PRIMARY = TextColor.color(0xFF9F45);
    private static final TextColor HIGHLIGHT = TextColor.color(0xFFD0A1);
    private static final TextColor TEXT = TextColor.color(0xFFFFFF);
    private static final TextColor MUTED = TextColor.color(0xB8ABA3);
    private static final TextColor DIM = TextColor.color(0x73655E);
    private static final int HELP_PAGE_SIZE = 8;

    private static final String PREFIX = "<#FF9F45>Kiln</#FF9F45> <#73655E>» </#73655E>";
    private static final String HEADER = "<#73655E><st>          </st></#73655E> <#FF9F45><title></#FF9F45> <#73655E><st>          </st></#73655E>";
    private static final String ROW = "<#B8ABA3><label>:</#B8ABA3> <white><value></white>";
    private static final String GROUP = "<color:<color>><label></color> <#73655E>(<count>)</#73655E><#B8ABA3>:</#B8ABA3> <white><names></white>";

    private static final String NO_PACK = "<#FF6B7A>The server sends no pack right now.</#FF6B7A> <#B8ABA3>Check <white>index</white> and <white>pack</white> in config.yml, then run <white>/kiln reload</white>.</#B8ABA3>";
    private static final String SENDING_OFF = "<#FF6B7A>Sending is switched off.</#FF6B7A> <#B8ABA3>Set <white>send.enabled</white> to <white>true</white> in config.yml, then run <white>/kiln reload</white>.</#B8ABA3>";
    private static final String NOBODY = "<#B8ABA3>Nobody is online.</#B8ABA3>";
    private static final String PUSHED = "<#B8ABA3>Offering the current pack to <white><count></white> online player(s) who are behind.</#B8ABA3>";
    private static final String RESENT = "<#B8ABA3>Offering the pack to <white><player></white> again from the start.</#B8ABA3>";
    private static final String RESENT_BEDROCK = "<#B8ABA3><white><player></white> is a Bedrock player and gets the Bedrock pack from Geyser, so there is nothing to send.</#B8ABA3>";
    private static final String RELOADING = "<#B8ABA3>Reading the config and the index again...</#B8ABA3>";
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
        MinecraftHelp<Source> help = help(manager);
        manager.command(root
            .commandDescription(Description.of("Browse every Kiln command"))
            .handler(context -> help.queryCommands("", context.sender())));
        manager.command(root.literal("help")
            .optional(QUERY, StringParser.greedyStringParser())
            .commandDescription(Description.of("Browse every Kiln command, or search for one"))
            .handler(context -> help.queryCommands(context.<String>optional(QUERY).orElse(""), context.sender())));
        manager.command(root.literal("info")
            .commandDescription(Description.of("The pack this server sends and how it sends it"))
            .handler(context -> this.info(sender(context))));
        manager.command(root.literal("players", "list")
            .commandDescription(Description.of("Who has the pack and who does not"))
            .handler(context -> this.players(sender(context))));
        manager.command(root.literal("player", "check")
            .required(PLAYER, PlayerParser.playerParser())
            .commandDescription(Description.of("One player's pack"))
            .handler(context -> this.player(sender(context), context.get(PLAYER))));
        manager.command(root.literal("push")
            .optional(PLAYER, PlayerParser.playerParser())
            .commandDescription(Description.of("Offer the pack to everybody behind, or to one player again"))
            .handler(context -> this.push(sender(context), context.<Player>optional(PLAYER).orElse(null))));
        manager.command(root.literal("reload")
            .commandDescription(Description.of("Read the config and the index again"))
            .handler(context -> this.reload(sender(context))));
    }

    /**
     * Build the paged help menu, the same one Hyperion has, in Kiln's colors. It leaves out
     * {@code /kiln} itself, which only opens this menu.
     */
    private static MinecraftHelp<Source> help(final PaperCommandManager<Source> manager) {
        return MinecraftHelp.<Source>builder()
            .commandManager(manager)
            .audienceProvider(Source::source)
            .commandPrefix("/" + ROOT + " help")
            .commandFilter(command -> command.components().size() > 1)
            .colors(MinecraftHelp.helpColors(PRIMARY, HIGHLIGHT, TEXT, MUTED, DIM))
            .messages(MinecraftHelp.MESSAGE_HELP_TITLE, "Kiln help")
            .messages(MinecraftHelp.MESSAGE_SHOWING_RESULTS_FOR_QUERY, "Search results for")
            .messages(MinecraftHelp.MESSAGE_NO_RESULTS_FOR_QUERY, "No commands match")
            .messages(MinecraftHelp.MESSAGE_AVAILABLE_COMMANDS, "Commands")
            .messages(MinecraftHelp.MESSAGE_CLICK_TO_SHOW_HELP, "Click for this command's help")
            .maxResultsPerPage(HELP_PAGE_SIZE)
            .build();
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
