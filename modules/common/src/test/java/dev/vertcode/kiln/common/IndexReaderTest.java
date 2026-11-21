package dev.vertcode.kiln.common;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.net.URI;
import java.util.List;

import org.junit.jupiter.api.Test;

class IndexReaderTest {

    private static final String INDEX = """
        {
          "schema": 2,
          "packs": {
            "demo": {
              "servers": ["demo*"],
              "version": "1.0.53",
              "java": {"file": "demo/g.zip", "sha1": "aa"},
              "bedrock": {"file": "demo/g.mcpack", "sha1": "BB", "uuid": "u"}
            },
            "otherserver": {
              "servers": ["*"],
              "version": "2.0.0",
              "java": {"file": "otherserver/o.zip", "sha1": "cc"}
            }
          }
        }
        """;

    @Test
    void keepsOnlyPacksWithABedrockFileResolvedAgainstTheIndex() {
        List<IndexEntry> entries = IndexReader.files(URI.create("https://cdn.example.com/kiln/packs.json"), INDEX, List.of(), "bedrock", ".mcpack");

        assertEquals(1, entries.size());
        assertEquals("https://cdn.example.com/kiln/demo/g.mcpack", entries.get(0).location().toString());
        assertEquals("bb", entries.get(0).sha1());
    }

    @Test
    void anEmptyListMeansEveryPackAndANamedListFilters() {
        URI location = URI.create("https://cdn.example.com/kiln/packs.json");
        assertEquals(0, IndexReader.files(location, INDEX, List.of("otherserver"), "bedrock", ".mcpack").size());
        assertEquals(1, IndexReader.files(location, INDEX, List.of("demo"), "bedrock", ".mcpack").size());
    }
}
