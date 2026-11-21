package dev.vertcode.kiln.paper;

import java.util.Map;
import java.util.function.Predicate;
import java.util.function.Supplier;

import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/**
 * {@code %kiln_icon_<id>%} through PlaceholderAPI: the glyph of an icon of the pack. A player who
 * cannot see it gets the fallback instead: a Bedrock player for an icon only Java draws, and,
 * when this server sends the pack, a player whose client has not loaded it. Only loaded when
 * PlaceholderAPI is installed.
 */
@NullMarked
public final class IconExpansion extends PlaceholderExpansion {

    private static final String ICON = "icon_";

    private final String identifier;
    private final String version;
    private final Supplier<Map<String, Icon>> icons;
    private final Predicate<Player> bedrock;
    private final Predicate<Player> withoutPack;
    private final Supplier<String> fallback;

    /**
     * @param identifier what the placeholders start with, {@code kiln}
     * @param version the plugin's version
     * @param icons the icons in use
     * @param bedrock tells Bedrock players apart
     * @param withoutPack whether a player has no pack loaded, as far as this server knows
     * @param fallback what a player who cannot see an icon gets
     */
    public IconExpansion(
        final String identifier,
        final String version,
        final Supplier<Map<String, Icon>> icons,
        final Predicate<Player> bedrock,
        final Predicate<Player> withoutPack,
        final Supplier<String> fallback
    ) {
        this.identifier = identifier;
        this.version = version;
        this.icons = icons;
        this.bedrock = bedrock;
        this.withoutPack = withoutPack;
        this.fallback = fallback;
    }

    @Override
    public String getIdentifier() {
        return this.identifier;
    }

    @Override
    public String getAuthor() {
        return "VertCode Development";
    }

    @Override
    public String getVersion() {
        return this.version;
    }

    @Override
    public boolean persist() {
        return true;
    }

    @Override
    public @Nullable String onRequest(final @Nullable OfflinePlayer offline, final String params) {
        if (!params.startsWith(ICON)) {
            return null;
        }

        Icon icon = this.icons.get().get(params.substring(ICON.length()));
        if (icon == null) {
            return null;
        }

        Player player = offline == null ? null : offline.getPlayer();
        if (player != null && ((this.bedrock.test(player) && !icon.bedrock()) || this.withoutPack.test(player))) {
            return this.fallback.get();
        }

        return icon.glyph();
    }
}
