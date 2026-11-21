package dev.vertcode.kiln.velocity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;

import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.jspecify.annotations.NullMarked;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

@NullMarked
class ProxySettingsTest {

    @TempDir
    Path folder;

    @Test
    void writesTheDefaultFileWhenMissing() throws IOException {
        ProxySettings settings = ProxySettings.load(this.folder);
        assertTrue(Files.exists(this.folder.resolve("config.yml")));
        assertEquals("", settings.index());
        assertTrue(settings.required());
        assertEquals(3, settings.offerDelaySeconds());
    }

    @Test
    void takesMissingKeysFromTheDefaults() throws IOException {
        Files.writeString(this.folder.resolve("config.yml"), """
            index: "https://packs.example.com/kiln/packs.json"
            required: false
            offer:
              delay-seconds: 5
            messages:
              choice:
                compat: "flat"
            """);

        ProxySettings settings = ProxySettings.load(this.folder);
        assertEquals("https://packs.example.com/kiln/packs.json", settings.index());
        assertFalse(settings.required());
        assertEquals(5, settings.offerDelaySeconds());
        assertEquals(15, settings.retrySeconds());
        assertEquals(Duration.ofSeconds(10), settings.timeout());
        assertEquals("flat", settings.word("choice.compat"));

        String usage = PlainTextComponentSerializer.plainText().serialize(settings.message("choice.usage", "flat"));
        assertTrue(usage.startsWith("You have the flat pack."), usage);
    }
}
