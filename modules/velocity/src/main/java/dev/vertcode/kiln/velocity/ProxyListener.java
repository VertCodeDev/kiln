package dev.vertcode.kiln.velocity;

import com.velocitypowered.api.event.Subscribe;
import com.velocitypowered.api.event.connection.DisconnectEvent;
import com.velocitypowered.api.event.player.PlayerResourcePackStatusEvent;
import com.velocitypowered.api.event.player.ServerPostConnectEvent;
import com.velocitypowered.api.event.player.configuration.PlayerFinishedConfigurationEvent;
import com.velocitypowered.api.network.ProtocolVersion;
import com.velocitypowered.api.proxy.Player;
import org.jspecify.annotations.NullMarked;

/**
 * Feeds joins, server switches, pack answers and quits to the {@link PackDelivery}.
 *
 * <p>A client on 1.20.2 or newer is offered its pack a few seconds after it finished configuring
 * with the server it joins, when it is in play and its world is up: an offer sent while it is still
 * configuring, or still shows "Loading terrain", loses its screen and goes unanswered. An older
 * client has no configuration state and is offered its pack a few seconds after it connects.
 */
@NullMarked
public final class ProxyListener {

    private final PackDelivery delivery;

    /**
     * @param delivery what decides and remembers who wears which pack
     */
    public ProxyListener(final PackDelivery delivery) {
        this.delivery = delivery;
    }

    @Subscribe
    public void onServerPostConnect(final ServerPostConnectEvent event) {
        Player player = event.getPlayer();
        if (player.getProtocolVersion().lessThan(ProtocolVersion.MINECRAFT_1_20_2)) {
            player.getCurrentServer().ifPresent(connection -> this.delivery.offerLater(player, connection.getServerInfo().getName()));
        }
    }

    @Subscribe
    public void onFinishedConfiguration(final PlayerFinishedConfigurationEvent event) {
        this.delivery.offerLater(event.player(), event.server().getServerInfo().getName());
    }

    @Subscribe
    public void onPackStatus(final PlayerResourcePackStatusEvent event) {
        this.delivery.answer(event);
    }

    @Subscribe
    public void onDisconnect(final DisconnectEvent event) {
        this.delivery.forget(event.getPlayer());
    }
}
