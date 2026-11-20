package dev.vertcode.kiln.paper;

import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

import com.github.retrooper.packetevents.event.PacketListenerAbstract;
import com.github.retrooper.packetevents.event.PacketSendEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerOpenWindow;
import net.kyori.adventure.text.Component;
import org.jspecify.annotations.NullMarked;

/**
 * Marks the title of every menu that opens for a Bedrock player, on the way out, so it works with
 * menus from any plugin. Runs on the connection's thread and only reads the current
 * {@link MenuMarks}, which a reload swaps whole.
 */
@NullMarked
public final class TitleListener extends PacketListenerAbstract {

    private final Supplier<MenuMarks> marks;
    private final BedrockPlayers bedrock;

    /**
     * @param marks the current menus
     * @param bedrock who plays on Bedrock
     */
    public TitleListener(final Supplier<MenuMarks> marks, final BedrockPlayers bedrock) {
        this.marks = marks;
        this.bedrock = bedrock;
    }

    @Override
    public void onPacketSend(final PacketSendEvent event) {
        if (event.getPacketType() != PacketType.Play.Server.OPEN_WINDOW) {
            return;
        }

        MenuMarks current = this.marks.get();
        UUID playerId = event.getUser().getUUID();
        if (current.size() == 0 || playerId == null || !this.bedrock.is(playerId)) {
            return;
        }

        WrapperPlayServerOpenWindow packet = new WrapperPlayServerOpenWindow(event);
        Optional<Component> marked = current.mark(packet.getTitle());
        if (marked.isPresent()) {
            packet.setTitle(marked.get());
            event.markForReEncode(true);
        }
    }
}
