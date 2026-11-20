package dev.vertcode.kiln.paper;

import java.io.IOException;
import java.time.Duration;
import java.util.concurrent.TimeUnit;

import com.github.retrooper.packetevents.PacketEvents;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.plugin.java.JavaPlugin;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/**
 * Kiln for Paper: reads a pack's menus from the index and marks their titles for Bedrock players,
 * so the Bedrock pack draws their backgrounds. {@code /kiln reload} reads them again after a
 * publish. Works on Paper, Folia and Canvas: the only work off the packet thread is the download, on
 * the async scheduler.
 */
@NullMarked
public final class KilnPaperPlugin extends JavaPlugin {

    private static final String NOT_SET = "Set index and pack in config.yml, then run /kiln reload";
    private static final String LOADED = "Marking %d menu(s) of %s for Bedrock players";
    private static final String FAILED = "Could not read the menus of %s (%s); titles stay as they are";

    private volatile MenuMarks marks = MenuMarks.NONE;
    private TitleListener listener = new TitleListener(() -> MenuMarks.NONE, new BedrockPlayers());

    @Override
    public void onEnable() {
        this.saveDefaultConfig();
        this.listener = new TitleListener(() -> this.marks, new BedrockPlayers());
        PacketEvents.getAPI().getEventManager().registerListener(this.listener);
        this.reload(null);
    }

    @Override
    public void onDisable() {
        PacketEvents.getAPI().getEventManager().unregisterListener(this.listener);
    }

    @Override
    public boolean onCommand(final CommandSender sender, final Command command, final String label, final String[] arguments) {
        if (arguments.length != 1 || !"reload".equalsIgnoreCase(arguments[0])) {
            sender.sendMessage("/kiln reload");
            return true;
        }

        sender.sendMessage("Reading the menus again...");
        this.reload(sender);
        return true;
    }

    private void reload(final @Nullable CommandSender sender) {
        this.reloadConfig();
        String index = this.getConfig().getString("index", "");
        String pack = this.getConfig().getString("pack", "");
        Duration timeout = Duration.ofSeconds(this.getConfig().getInt("timeout-seconds", 15));
        if (index == null || index.isBlank() || pack == null || pack.isBlank()) {
            this.getLogger().warning(NOT_SET);
            this.tell(sender, NOT_SET);
            return;
        }

        this.getServer().getAsyncScheduler().runDelayed(this, task -> {
            try {
                MenuMarks loaded = new MenuLoader(timeout).load(index, pack);
                this.marks = loaded;
                this.getLogger().info(String.format(LOADED, loaded.size(), pack));
                this.tell(sender, String.format(LOADED, loaded.size(), pack));
            } catch (final IOException | RuntimeException exception) {
                this.getLogger().warning(String.format(FAILED, pack, exception.getMessage()));
                this.tell(sender, String.format(FAILED, pack, exception.getMessage()));
            }
        }, 1, TimeUnit.MILLISECONDS);
    }

    private void tell(final @Nullable CommandSender sender, final String message) {
        if (sender != null) {
            sender.sendMessage(message);
        }
    }
}
