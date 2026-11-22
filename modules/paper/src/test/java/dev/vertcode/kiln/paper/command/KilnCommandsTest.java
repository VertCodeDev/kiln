package dev.vertcode.kiln.paper.command;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.Instant;

import org.jspecify.annotations.NullMarked;
import org.junit.jupiter.api.Test;

/**
 * How {@code /kiln} words a time.
 */
@NullMarked
class KilnCommandsTest {

    @Test
    void aTimeReadsInTheOneUnitThatFits() {
        Instant now = Instant.now();

        assertEquals("never", KilnCommands.ago(null));
        assertEquals("5 second(s) ago", KilnCommands.ago(now.minusSeconds(5L)));
        assertEquals("3 minute(s) ago", KilnCommands.ago(now.minusSeconds(200L)));
        assertEquals("2 hour(s) ago", KilnCommands.ago(now.minusSeconds(7300L)));
        // A clock that jumped back never reads as a negative time.
        assertEquals("0 second(s) ago", KilnCommands.ago(now.plusSeconds(30L)));
    }
}
