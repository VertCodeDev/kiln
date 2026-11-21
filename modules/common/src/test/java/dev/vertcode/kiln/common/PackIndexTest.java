package dev.vertcode.kiln.common;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URI;
import java.util.List;

import org.jspecify.annotations.NullMarked;
import org.junit.jupiter.api.Test;

@NullMarked
class PackIndexTest {

    private static final URI LOCATION = URI.create("https://packs.example.com/servers/packs.json");
    private static final String PACK_SHA1 = "3f786850e387550fdab836ed7e6dc881de23001b";
    private static final String EVENT_SHA1 = "89e6c98d92887913cadf06b2adb97f26cde4849b";

    private static final String INDEX = """
        {
          "schema": 1,
          "packs": {
            "myserver": {
              "servers": ["Hub", "survival", "survival-*"],
              "version": "1.0.11",
              "file": "myserver/myserver-1.0.11-ab12cd3.zip",
              "sha1": "%s",
              "size": 18233111
            },
            "event": {
              "servers": ["event", "survival-event-*"],
              "version": "0.1.0",
              "file": "event/event-0.1.0-9f3e1a0.zip",
              "sha1": "%s"
            }
          }
        }
        """.formatted(PACK_SHA1, EVENT_SHA1);

    @Test
    void resolvesFilesAgainstTheIndex() {
        PackIndex index = PackIndex.parse(LOCATION, INDEX);

        JavaPack myserver = index.forServer("survival").orElseThrow();
        assertEquals("https://packs.example.com/servers/myserver/myserver-1.0.11-ab12cd3.zip", myserver.url().toString());
        assertEquals("1.0.11", myserver.version());
        assertEquals("3f78685", myserver.shortHash());
    }

    @Test
    void matchesNamesWithoutCaseThenTheLongestPrefix() {
        PackIndex index = PackIndex.parse(LOCATION, INDEX);

        assertEquals("myserver", index.forServer("HUB").orElseThrow().id());
        assertEquals("myserver", index.forServer("survival-01").orElseThrow().id());
        assertEquals("event", index.forServer("survival-event-01").orElseThrow().id());
        assertTrue(index.forServer("build").isEmpty());
        assertTrue(index.forServer("hub-2").isEmpty());
    }

    @Test
    void aBareWildcardCoversEveryOtherServer() {
        PackIndex index = PackIndex.parse(LOCATION, INDEX.replace("\"Hub\", \"survival\", \"survival-*\"", "\"*\""));

        assertEquals("myserver", index.forServer("build").orElseThrow().id());
        assertEquals("myserver", index.forServer("hub-2").orElseThrow().id());
        assertEquals("event", index.forServer("event").orElseThrow().id());
        assertEquals("event", index.forServer("survival-event-01").orElseThrow().id());
    }

    @Test
    void keepsTheOrderOfTheIndex() {
        PackIndex index = PackIndex.parse(LOCATION, INDEX);

        assertEquals("myserver", index.packs().get(0).id());
        assertEquals("event", index.packs().get(1).id());
    }

    @Test
    void sameBuildSameClientId() {
        PackIndex first = PackIndex.parse(LOCATION, INDEX);
        PackIndex second = PackIndex.parse(LOCATION, INDEX);

        assertEquals(first.forServer("survival").orElseThrow().clientId(), second.forServer("survival").orElseThrow().clientId());
    }

    @Test
    void rejectsAServerUnderTwoPacks() {
        String clashing = INDEX.replace("\"event\", \"survival-event-*\"", "\"survival\"");

        assertThrows(IllegalArgumentException.class, () -> PackIndex.parse(LOCATION, clashing));
    }

    @Test
    void rejectsWhatItCannotServeFrom() {
        assertThrows(IllegalArgumentException.class, () -> PackIndex.parse(LOCATION, "not json"));
        assertThrows(IllegalArgumentException.class, () -> PackIndex.parse(LOCATION, "[]"));
        assertThrows(IllegalArgumentException.class, () -> PackIndex.parse(LOCATION, INDEX.replace("\"schema\": 1", "\"schema\": 3")));
        assertThrows(IllegalArgumentException.class, () -> PackIndex.parse(LOCATION, INDEX.replace(PACK_SHA1, "abc")));
        assertThrows(IllegalArgumentException.class, () -> PackIndex.parse(LOCATION, INDEX.replace("survival-*", "survival-*-x")));
        assertThrows(IllegalArgumentException.class, () -> PackIndex.parse(LOCATION, INDEX.replace("\"survival-*\"", "\"**\"")));
        assertThrows(IllegalArgumentException.class, () -> PackIndex.parse(LOCATION, INDEX.replace("myserver/myserver-1.0.11-ab12cd3.zip", "ftp://elsewhere/pack.zip")));
    }

    @Test
    void aCompatBuildBelongsToThePackItIsNamedAfter() {
        String withCompat = INDEX.replace("""
                "event": {""", """
                "myserver-compat": {
                  "servers": [],
                  "version": "1.0.11",
                  "file": "myserver-compat/myserver-compat-1.0.11-ab12cd3.zip",
                  "sha1": "%s"
                },
                "event": {""".formatted(EVENT_SHA1));
        PackIndex index = PackIndex.parse(LOCATION, withCompat);
        JavaPack myserver = index.forServer("survival").orElseThrow();
        JavaPack compat = index.compatOf(myserver).orElseThrow();

        assertEquals("myserver-compat", compat.id());
        assertTrue(index.compatOf(compat).isEmpty());
        assertTrue(index.compatOf(index.forServer("event").orElseThrow()).isEmpty());
        assertEquals(myserver, index.forServer("survival-02").orElseThrow());
    }

    @Test
    void readsTheJavaFileOfASchemaTwoIndex() {
        String kiln = """
            {
              "schema": 2,
              "packs": {
                "demo": {
                  "servers": ["demo*"],
                  "version": "1.0.53",
                  "java": { "file": "demo/demo-1.0.53-5e2d8a7.zip", "sha1": "%s" },
                  "bedrock": { "file": "demo/demo-1.0.53-5e2d8a7.mcpack", "sha1": "%s", "uuid": "3f2b9c1e-7a4d-4e8b-9c2a-5d1e6f7a8b90" }
                }
              }
            }
            """.formatted(PACK_SHA1, EVENT_SHA1);
        PackIndex index = PackIndex.parse(LOCATION, kiln);

        JavaPack pack = index.forServer("demo-1").orElseThrow();
        assertEquals("https://packs.example.com/servers/demo/demo-1.0.53-5e2d8a7.zip", pack.url().toString());
        assertEquals(PACK_SHA1, pack.sha1());
    }

    @Test
    void anEmptyIndexOffersNothing() {
        PackIndex index = PackIndex.parse(LOCATION, "{\"schema\": 1, \"packs\": {}}");

        assertTrue(index.isEmpty());
        assertTrue(index.forServer("hub").isEmpty());
    }

    @Test
    void readsSchemaTwoAndSkipsBedrockOnlyPacks() {
        PackIndex index = PackIndex.parse(LOCATION, """
            {
              "schema": 2,
              "packs": {
                "demo": {
                  "servers": ["demo*"],
                  "version": "1.0.364",
                  "java": {"file": "demo/g.zip", "sha1": "6C3FEC4F1BA1B7FB6380C309A5A5BCCA88A71DE4"},
                  "bedrock": {"file": "demo/g.mcpack", "sha1": "aa", "uuid": "u"}
                },
                "pocket": {
                  "servers": [],
                  "version": "1.0.0",
                  "bedrock": {"file": "pocket/p.mcpack", "sha1": "bb", "uuid": "v"}
                }
              }
            }
            """);

        JavaPack pack = index.pack("demo").orElseThrow();
        assertEquals("6c3fec4f1ba1b7fb6380c309a5a5bcca88a71de4", pack.sha1());
        assertEquals(pack, index.forServer("demo-dev").orElseThrow());
        assertTrue(index.pack("pocket").isEmpty());
        assertEquals(1, index.packs().size());
    }

    @Test
    void givesEachBuildItsOwnClientId() {
        JavaPack first = new JavaPack("a", List.of(), "1", URI.create("https://x/a.zip"), "3f786850e387550fdab836ed7e6dc881de23001b");
        JavaPack same = new JavaPack("b", List.of(), "2", URI.create("https://x/b.zip"), "3f786850e387550fdab836ed7e6dc881de23001b");
        JavaPack other = new JavaPack("a", List.of(), "1", URI.create("https://x/a.zip"), "0000000000000000000000000000000000000000");
        assertEquals(first.clientId(), same.clientId());
        assertNotEquals(first.clientId(), other.clientId());
    }
}
