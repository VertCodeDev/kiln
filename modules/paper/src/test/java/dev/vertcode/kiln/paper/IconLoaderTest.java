package dev.vertcode.kiln.paper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;

import org.junit.jupiter.api.Test;

class IconLoaderTest {

    @Test
    void readsEveryIconAndWhetherBedrockDrawsIt() {
        Map<String, Icon> icons = IconLoader.parse("""
            {"icons": {
              "coin": {"glyph": "\\uEA01", "codepoint": "U+EA01", "bedrock": true},
              "banner": {"glyph": "\\uE414", "codepoint": "U+E414", "bedrock": false}
            }}
            """);

        assertEquals(2, icons.size());
        assertEquals("", icons.get("coin").glyph());
        assertTrue(icons.get("coin").bedrock());
        assertFalse(icons.get("banner").bedrock());
    }
}
