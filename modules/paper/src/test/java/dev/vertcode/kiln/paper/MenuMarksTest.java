package dev.vertcode.kiln.paper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.junit.jupiter.api.Test;

class MenuMarksTest {

    private static final String MENUS = """
        {
          "schema": 1,
          "menus": [ { "id": "shop", "marker": "\\u00a7w\\u00a7y\\u00a70\\u00a70\\u00a7r", "match": "\\ue101" } ],
          "strip": [ "\\uf808", "\\ue101" ]
        }
        """;

    @Test
    void marksTheMenuAndTakesOutWhatBedrockCannotDraw() {
        MenuMarks marks = MenuMarks.parse(MENUS.getBytes(StandardCharsets.UTF_8));
        Component title = Component.text("").append(Component.text("Shop", NamedTextColor.GOLD));

        Component marked = marks.mark(title).orElseThrow();

        assertEquals("§w§y§0§0§rShop", PlainTextComponentSerializer.plainText().serialize(marked));
    }

    @Test
    void leavesOtherMenusAlone() {
        MenuMarks marks = MenuMarks.parse(MENUS.getBytes(StandardCharsets.UTF_8));
        assertTrue(marks.mark(Component.text("Chest")).isEmpty());
    }
}
