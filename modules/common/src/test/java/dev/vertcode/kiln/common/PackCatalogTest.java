package dev.vertcode.kiln.common;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * A read that finds the same index costs nothing but the download.
 */
class PackCatalogTest {

    private static final URI LOCATION = URI.create("https://cdn.example.com/kiln/packs.json");
    private static final String INDEX = """
        {"schema": 2, "packs": {"demo": {"servers": ["*"], "version": "%s",
          "java": {"file": "demo/g.zip", "sha1": "%s"}}}}
        """;

    @TempDir
    Path folder;

    @Test
    void theSameIndexIsNotParsedLoggedOrWrittenAgain() throws Exception {
        List<String> lines = new ArrayList<>();
        Path cache = this.folder.resolve("index-cache.json");
        PackCatalog catalog = new PackCatalog(cache, log(lines));
        String first = INDEX.formatted("1.0.1100", "a".repeat(40));

        assertTrue(catalog.accept(LOCATION, first, Instant.ofEpochSecond(1L)));
        PackIndex served = catalog.index();
        assertEquals(1, lines.size());
        assertEquals(first, Files.readString(cache, StandardCharsets.UTF_8));

        // Mark the copy on disk: a second write would put the index back.
        Files.writeString(cache, "untouched", StandardCharsets.UTF_8);
        assertTrue(catalog.accept(LOCATION, first, Instant.ofEpochSecond(2L)));

        assertSame(served, catalog.index());
        assertEquals(1, lines.size());
        assertEquals("untouched", Files.readString(cache, StandardCharsets.UTF_8));
        assertEquals(Instant.ofEpochSecond(2L), catalog.readAt());
    }

    @Test
    void aNewBuildIsServedAndABadOneKeepsTheLastGood() {
        List<String> lines = new ArrayList<>();
        PackCatalog catalog = new PackCatalog(this.folder.resolve("index-cache.json"), log(lines));
        assertNull(catalog.json());

        String first = INDEX.formatted("1.0.1100", "a".repeat(40));
        String second = INDEX.formatted("1.0.1101", "b".repeat(40));
        catalog.accept(LOCATION, first, Instant.now());
        assertTrue(catalog.accept(LOCATION, second, Instant.now()));
        assertEquals("1.0.1101", catalog.index().pack("demo").orElseThrow().version());
        assertEquals(second, catalog.json());

        assertFalse(catalog.accept(LOCATION, "{}", Instant.now()));
        assertEquals(second, catalog.json());
        assertEquals("1.0.1101", catalog.index().pack("demo").orElseThrow().version());
    }

    private static KilnLog log(final List<String> lines) {
        return new KilnLog() {
            @Override
            public void info(final String message) {
                lines.add(message);
            }

            @Override
            public void warn(final String message) {
                lines.add(message);
            }
        };
    }
}
