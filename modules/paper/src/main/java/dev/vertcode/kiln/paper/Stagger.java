package dev.vertcode.kiln.paper;

import org.jspecify.annotations.NullMarked;

/**
 * Spreads a new build over the players online, a few at a time, instead of offering it to everyone
 * in the same tick. Every client that takes a new pack reloads its resources and freezes for a few
 * seconds, and they all download it at once; spread out, the server and the storage see a steady
 * trickle, and the players never all freeze together.
 *
 * @param batch how many players are offered the pack together, at least 1
 * @param intervalTicks how many ticks pass between two batches, 0 for all at once
 */
@NullMarked
public record Stagger(int batch, long intervalTicks) {

    /**
     * Everyone at once, as before staggering existed.
     */
    public static final Stagger NONE = new Stagger(Integer.MAX_VALUE, 0L);

    /**
     * @param batch how many players are offered the pack together; below 1 counts as 1
     * @param intervalTicks how many ticks pass between two batches; below 0 counts as 0
     */
    public Stagger {
        batch = Math.max(1, batch);
        intervalTicks = Math.max(0L, intervalTicks);
    }

    /**
     * @param position where a player stands in the line, from 0
     * @return how many ticks from now that player is offered the pack, 0 for at once
     */
    public long delay(final int position) {
        return (Math.max(0, position) / this.batch) * this.intervalTicks;
    }

    /**
     * @param players how many players are offered the pack
     * @return how many ticks pass until the last of them is offered it
     */
    public long span(final int players) {
        return players <= 0 ? 0L : this.delay(players - 1);
    }
}
