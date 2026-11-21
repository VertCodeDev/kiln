package dev.vertcode.kiln.font;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class IconListTest {

    @Test
    void namesAGlyphAfterItsTexture() {
        assertEquals("coin", IconList.name("demo:font/icons/coin.png"));
        assertEquals("star", IconList.name("demo:font/ranks/star.png"));
        assertEquals("pet_bag", IconList.name("font/menus/pet_bag.png"));
        assertEquals("my_icon", IconList.name("x:font/My-Icon.png"));
    }
}
