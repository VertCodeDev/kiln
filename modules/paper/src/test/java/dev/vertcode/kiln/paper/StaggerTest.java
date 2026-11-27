package dev.vertcode.kiln.paper;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.jspecify.annotations.NullMarked;
import org.junit.jupiter.api.Test;

/**
 * How a push spreads over the players online.
 */
@NullMarked
class StaggerTest {

    @Test
    void offersOneBatchPerInterval() {
        Stagger stagger = new Stagger(5, 20L);

        assertEquals(0L, stagger.delay(0));
        assertEquals(0L, stagger.delay(4));
        assertEquals(20L, stagger.delay(5));
        assertEquals(40L, stagger.delay(12));
        // 100 players, 5 a second: the last one gets it 19 seconds in.
        assertEquals(380L, stagger.span(100));
        assertEquals(0L, stagger.span(0));
    }

    @Test
    void noIntervalOrNoneSendsToEveryoneAtOnce() {
        assertEquals(0L, new Stagger(5, 0L).delay(1000));
        assertEquals(0L, Stagger.NONE.delay(1000));
    }

    @Test
    void badSettingsAreClampedToSafeOnes() {
        Stagger stagger = new Stagger(0, -5L);

        assertEquals(1, stagger.batch());
        assertEquals(0L, stagger.intervalTicks());
        assertEquals(10L, new Stagger(-3, 10L).delay(1));
    }
}
