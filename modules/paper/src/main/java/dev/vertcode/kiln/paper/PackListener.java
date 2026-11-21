package dev.vertcode.kiln.paper;

import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerResourcePackStatusEvent;
import org.jspecify.annotations.NullMarked;

/**
 * Feeds joins, pack answers and quits to the {@link PackSender}.
 */
@NullMarked
public final class PackListener implements Listener {

    private final PackSender sender;

    /**
     * @param sender what decides and remembers who wears which pack
     */
    public PackListener(final PackSender sender) {
        this.sender = sender;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(final PlayerJoinEvent event) {
        this.sender.offerLater(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onStatus(final PlayerResourcePackStatusEvent event) {
        this.sender.answer(event);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(final PlayerQuitEvent event) {
        this.sender.forget(event.getPlayer().getUniqueId());
    }
}
