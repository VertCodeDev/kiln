package dev.vertcode.kiln.item;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class IconFaceTest {

    @Test
    void turnsFacesAQuarterAtATime() {
        assertEquals("east", IconFace.turned("north", 1));
        assertEquals("north", IconFace.turned("west", 1));
        assertEquals("west", IconFace.turned("north", 3));
        assertEquals("up", IconFace.turned("up", 2));
    }
}
