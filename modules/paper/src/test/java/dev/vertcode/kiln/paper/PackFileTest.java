package dev.vertcode.kiln.paper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import java.net.URI;

import dev.vertcode.kiln.common.IndexEntry;
import org.jspecify.annotations.NullMarked;
import org.junit.jupiter.api.Test;

/**
 * Finding a pack's menus and icons in the index text the plugin already has.
 */
@NullMarked
class PackFileTest {

    private static final URI LOCATION = URI.create("https://cdn.example.com/kiln/packs.json");
    private static final String INDEX = """
        {
          "schema": 2,
          "packs": {
            "demo": {
              "servers": ["*"],
              "version": "%s",
              "java": {"file": "demo/g.zip", "sha1": "aa"},
              "menus": {"file": "demo/g.menus.json", "sha1": "%s"},
              "icons": {"file": "demo/g.icons.json", "sha1": "CC"}
            },
            "plain": {
              "servers": ["plain"],
              "version": "1.0.0",
              "java": {"file": "plain/p.zip", "sha1": "dd"}
            }
          }
        }
        """;

    @Test
    void findsTheFileResolvedAgainstTheIndex() throws IOException {
        IndexEntry menus = PackFile.find(LOCATION, INDEX.formatted("1.0.1100", "bb"), "demo", PackFile.MENUS, MenuLoader.NO_MENUS);
        IndexEntry icons = PackFile.find(LOCATION, INDEX.formatted("1.0.1100", "bb"), "demo", PackFile.ICONS, IconLoader.NO_ICONS);

        assertEquals("https://cdn.example.com/kiln/demo/g.menus.json", menus.location().toString());
        assertEquals("bb", menus.sha1());
        assertEquals("cc", icons.sha1());
    }

    @Test
    void theSameFileInTheSameBuildIsEqualSoItIsNotDownloadedAgain() throws IOException {
        IndexEntry first = PackFile.find(LOCATION, INDEX.formatted("1.0.1100", "bb"), "demo", PackFile.MENUS, MenuLoader.NO_MENUS);
        IndexEntry again = PackFile.find(LOCATION, INDEX.formatted("1.0.1100", "bb"), "demo", PackFile.MENUS, MenuLoader.NO_MENUS);
        IndexEntry changed = PackFile.find(LOCATION, INDEX.formatted("1.0.1101", "ee"), "demo", PackFile.MENUS, MenuLoader.NO_MENUS);

        assertEquals(first, again);
        assertNotEquals(first, changed);
    }

    @Test
    void tellsAMissingPackFromAPackWithoutTheFile() {
        IOException noPack = assertThrows(IOException.class, () -> PackFile.find(LOCATION, INDEX.formatted("1", "bb"), "other", PackFile.MENUS, MenuLoader.NO_MENUS));
        IOException noFile = assertThrows(IOException.class, () -> PackFile.find(LOCATION, INDEX.formatted("1", "bb"), "plain", PackFile.MENUS, MenuLoader.NO_MENUS));

        assertEquals("the index has no pack other", noPack.getMessage());
        assertEquals(String.format(MenuLoader.NO_MENUS, "plain"), noFile.getMessage());
    }
}
