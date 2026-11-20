package dev.vertcode.kiln.geyser;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PackCacheTest {

    @TempDir
    Path folder;

    @Test
    void storesAMatchingDownloadAndRefusesAWrongOne() throws Exception {
        PackCache cache = new PackCache(this.folder);
        byte[] bytes = "pack".getBytes(StandardCharsets.UTF_8);
        BedrockEntry entry = new BedrockEntry("demo", "1.0.0", URI.create("https://x/y.mcpack"), PackCache.sha1(bytes));

        Path stored = cache.store(entry, bytes);
        assertEquals(stored, cache.exact(entry).orElseThrow());
        assertEquals(stored, cache.newest("demo").orElseThrow());

        BedrockEntry wrong = new BedrockEntry("demo", "1.0.1", URI.create("https://x/z.mcpack"), "0".repeat(40));
        assertThrows(IOException.class, () -> cache.store(wrong, bytes));
        assertTrue(cache.newest("dem").isEmpty());
    }
}
