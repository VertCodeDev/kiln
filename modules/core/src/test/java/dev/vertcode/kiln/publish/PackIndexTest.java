package dev.vertcode.kiln.publish;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

class PackIndexTest {

    @Test
    void aSchemaOneIndexKeepsItsPacksAndOnlyTheOwnEntryChanges() {
        String old = """
            {"schema":1,"packs":{"otherserver":{"servers":["*"],"file":"otherserver/o.zip","sha1":"aa"}}}
            """;
        PackIndex index = PackIndex.read(Optional.of(old.getBytes(StandardCharsets.UTF_8)));
        index.put("demo", List.of("demo*"), "1.0.4", new IndexFile("demo/g.zip", "bb", Optional.empty()),
            Optional.of(new IndexFile("demo/g.mcpack", "cc", Optional.of("uuid"))), Optional.empty(), Optional.empty());

        JsonObject root = JsonParser.parseString(new String(index.bytes(), StandardCharsets.UTF_8)).getAsJsonObject();
        assertEquals(2, root.get("schema").getAsInt());
        JsonObject otherserver = root.getAsJsonObject("packs").getAsJsonObject("otherserver");
        assertEquals("otherserver/o.zip", otherserver.getAsJsonObject("java").get("file").getAsString());
        assertFalse(otherserver.has("file"));
        JsonObject demo = root.getAsJsonObject("packs").getAsJsonObject("demo");
        assertEquals("uuid", demo.getAsJsonObject("bedrock").get("uuid").getAsString());
        assertEquals("demo*", demo.getAsJsonArray("servers").get(0).getAsString());
    }
}
