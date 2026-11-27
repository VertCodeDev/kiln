package dev.vertcode.kiln.paper;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.jspecify.annotations.NullMarked;

/**
 * The {@code send:} part of {@code config.yml}: whether this server sends the Java pack, and how.
 *
 * @param enabled whether this server sends the pack; off behind a proxy that sends it
 * @param required whether a player who declines the pack, or cannot download it, is kicked
 * @param delaySeconds how long after a join the pack is offered, so the offer is not lost under
 *     the "Loading terrain" screen
 * @param checkMinutes how often the index is read again to find a new publish, 0 for only on
 *     {@code /kiln reload}
 * @param pushOnChange whether a new build is offered to everybody online as soon as it is found
 * @param push how a push spreads over the players online
 * @param prompt the text on the client's pack screen
 * @param declined the kick message for a player who declined a required pack
 * @param failed the kick message for a player whose client could not download it
 */
@NullMarked
public record SendSettings(
    boolean enabled,
    boolean required,
    long delaySeconds,
    long checkMinutes,
    boolean pushOnChange,
    Stagger push,
    Component prompt,
    Component declined,
    Component failed
) {

    private static final long TICKS_PER_SECOND = 20L;

    /**
     * Sending off, for before the config is read.
     */
    public static final SendSettings OFF = new SendSettings(false, false, 3, 0, false, Stagger.NONE, Component.empty(), Component.empty(), Component.empty());

    /**
     * @param config the plugin's config
     * @return the settings under {@code send:}, with defaults for missing keys
     */
    public static SendSettings read(final FileConfiguration config) {
        ConfigurationSection send = config.getConfigurationSection("send");
        if (send == null) {
            return OFF;
        }

        MiniMessage text = MiniMessage.miniMessage();
        return new SendSettings(
            send.getBoolean("enabled", false),
            send.getBoolean("required", false),
            Math.max(0, send.getLong("delay-seconds", 3)),
            Math.max(0, send.getLong("check-minutes", 5)),
            send.getBoolean("push-on-change", true),
            new Stagger(send.getInt("push.players", 5), Math.round(Math.max(0.0, send.getDouble("push.every-seconds", 1.0)) * TICKS_PER_SECOND)),
            text.deserialize(send.getString("messages.prompt", "")),
            text.deserialize(send.getString("messages.declined", "")),
            text.deserialize(send.getString("messages.failed", ""))
        );
    }
}
