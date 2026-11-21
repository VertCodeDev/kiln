package dev.vertcode.kiln.velocity;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

import com.velocitypowered.api.command.CommandSource;
import com.velocitypowered.api.command.SimpleCommand;
import com.velocitypowered.api.proxy.server.RegisteredServer;
import com.velocitypowered.api.proxy.server.ServerInfo;
import dev.vertcode.kiln.common.JavaPack;
import dev.vertcode.kiln.common.PackIndex;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.jspecify.annotations.NullMarked;

/**
 * {@code /vkiln}: staff commands for the packs.
 *
 * <pre>
 * /vkiln            every pack of the index, the servers that wear it and the servers no pack covers
 * /vkiln reload     read config.yml and the index again
 * /vkiln push       offer the current build to whoever is online and behind
 * </pre>
 */
@NullMarked
public final class KilnCommand implements SimpleCommand {

    /**
     * The permission every leaf needs.
     */
    public static final String PERMISSION = "kiln.admin";

    private static final List<String> LEAVES = List.of("reload", "push");
    private static final String SEPARATOR = ", ";

    private final KilnVelocityPlugin plugin;

    /**
     * @param plugin the plugin, which holds the index and the delivery
     */
    public KilnCommand(final KilnVelocityPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public void execute(final Invocation invocation) {
        CommandSource source = invocation.source();
        String leaf = invocation.arguments().length == 0 ? "" : invocation.arguments()[0].toLowerCase(Locale.ROOT);
        switch (leaf) {
            case "" -> this.status(source);
            case "reload" -> {
                source.sendMessage(Component.text("Reading config.yml and the index again...", NamedTextColor.GRAY));
                this.plugin.reload().whenComplete((read, failure) -> {
                    if (failure != null || !Boolean.TRUE.equals(read)) {
                        source.sendMessage(Component.text("The index could not be read; the last good one stays. The console says why.", NamedTextColor.RED));
                        return;
                    }

                    this.status(source);
                });
            }
            case "push" -> source.sendMessage(Component.text("Offered the current pack to " + this.plugin.delivery().push() + " player(s).", NamedTextColor.GRAY));
            default -> source.sendMessage(Component.text("/vkiln [reload|push]", NamedTextColor.RED));
        }
    }

    @Override
    public List<String> suggest(final Invocation invocation) {
        String[] arguments = invocation.arguments();
        if (arguments.length > 1) {
            return List.of();
        }

        String typed = arguments.length == 0 ? "" : arguments[0].toLowerCase(Locale.ROOT);
        return LEAVES.stream().filter(leaf -> leaf.startsWith(typed)).toList();
    }

    @Override
    public boolean hasPermission(final Invocation invocation) {
        return invocation.source().hasPermission(PERMISSION);
    }

    private void status(final CommandSource source) {
        Instant readAt = this.plugin.catalog().readAt();
        if (readAt == null) {
            source.sendMessage(Component.text("No index has been read yet. Check index in config.yml and the console.", NamedTextColor.RED));
            return;
        }

        PackIndex index = this.plugin.catalog().index();
        long minutes = Duration.between(readAt, Instant.now()).toMinutes();
        source.sendMessage(Component.text("Packs (index read " + minutes + " min ago):", NamedTextColor.GRAY));
        for (JavaPack pack : index.packs()) {
            String servers = pack.servers().isEmpty() ? "no servers" : String.join(SEPARATOR, pack.servers());
            source.sendMessage(Component.text("  " + pack.id() + " " + pack.version() + " (" + pack.shortHash() + ") - " + servers, NamedTextColor.WHITE));
        }

        // A server nothing matched is nearly always a name missing from a pack's servers: list.
        String uncovered = this.plugin.proxy().getAllServers().stream()
            .map(RegisteredServer::getServerInfo)
            .map(ServerInfo::getName)
            .filter(name -> index.forServer(name).isEmpty())
            .sorted()
            .collect(Collectors.joining(SEPARATOR));
        if (!uncovered.isEmpty()) {
            source.sendMessage(Component.text("  No pack - " + uncovered, NamedTextColor.RED));
        }
    }
}
