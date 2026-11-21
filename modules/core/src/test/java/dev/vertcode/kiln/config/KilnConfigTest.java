package dev.vertcode.kiln.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class KilnConfigTest {

    @TempDir
    Path folder;

    @Test
    void hyperionIsOptionalAndGoesBeneathTheOwnSources() throws Exception {
        Files.writeString(this.folder.resolve("kiln.yml"), """
            pack:
              id: test
            sources: [pack]
            integrations:
              hyperion:
                from: hyperion.zip
            """);
        KilnConfig config = KilnConfig.load(this.folder);

        assertEquals(2, config.sources().size());
        assertEquals("hyperion", config.sources().get(0).label());
        assertTrue(config.sources().get(0).optional());
        assertFalse(config.publish().isPresent());
    }

    @Test
    void aBadIdSaysWhichKeyIsWrong() throws Exception {
        Files.writeString(this.folder.resolve("kiln.yml"), "pack:\n  id: Bad Id\nsources: [pack]\n");
        KilnConfigException exception = assertThrows(KilnConfigException.class, () -> KilnConfig.load(this.folder));
        assertTrue(exception.getMessage().startsWith("pack.id"));
    }
}
