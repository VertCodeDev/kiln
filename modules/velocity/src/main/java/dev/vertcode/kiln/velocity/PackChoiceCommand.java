package dev.vertcode.kiln.velocity;

import java.util.List;
import java.util.Locale;

import com.velocitypowered.api.command.SimpleCommand;
import com.velocitypowered.api.proxy.Player;
import org.jspecify.annotations.NullMarked;

/**
 * {@code /pack full} and {@code /pack compat}: a player picks the full build or the compat build
 * (no overlays) of the pack for the rest of their session.
 */
@NullMarked
public final class PackChoiceCommand implements SimpleCommand {

    private static final String FULL = "full";
    private static final String COMPAT = "compat";
    private static final List<String> LEAVES = List.of(FULL, COMPAT);

    private final KilnVelocityPlugin plugin;

    /**
     * @param plugin the plugin, which holds the delivery and the settings
     */
    public PackChoiceCommand(final KilnVelocityPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public void execute(final Invocation invocation) {
        if (!(invocation.source() instanceof Player player)) {
            return;
        }

        ProxySettings settings = this.plugin.settings();
        PackDelivery delivery = this.plugin.delivery();
        if (this.plugin.bedrock().is(player)) {
            player.sendMessage(settings.message("choice.bedrock"));
            return;
        }

        if (!delivery.hasPack(player)) {
            player.sendMessage(settings.message("choice.no-pack"));
            return;
        }

        String[] arguments = invocation.arguments();
        String leaf = arguments.length == 0 ? "" : arguments[0].toLowerCase(Locale.ROOT);
        boolean current = delivery.isCompat(player);
        switch (leaf) {
            case FULL -> this.choose(player, current, false);
            case COMPAT -> this.choose(player, current, true);
            default -> player.sendMessage(settings.message("choice.usage", this.build(current)));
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

    private void choose(final Player player, final boolean current, final boolean compat) {
        ProxySettings settings = this.plugin.settings();
        if (current == compat) {
            player.sendMessage(settings.message("choice.already", this.build(compat)));
            return;
        }

        player.sendMessage(settings.message(compat ? "choice.to-compat" : "choice.to-full"));
        this.plugin.delivery().choose(player, compat);
    }

    private String build(final boolean compat) {
        return this.plugin.settings().word(compat ? "choice.compat" : "choice.full");
    }
}
