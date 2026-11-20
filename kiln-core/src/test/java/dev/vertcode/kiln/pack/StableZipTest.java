package dev.vertcode.kiln.pack;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;

import org.junit.jupiter.api.Test;

class StableZipTest {

    @Test
    void theSameFilesInAnyOrderMakeTheSameBytes() throws Exception {
        Map<String, byte[]> first = new LinkedHashMap<>();
        first.put("b.txt", "two".getBytes(StandardCharsets.UTF_8));
        first.put("a.txt", "one".getBytes(StandardCharsets.UTF_8));
        Map<String, byte[]> second = new LinkedHashMap<>();
        second.put("a.txt", "one".getBytes(StandardCharsets.UTF_8));
        second.put("b.txt", "two".getBytes(StandardCharsets.UTF_8));

        byte[] one = StableZip.write(first);
        Thread.sleep(1100);
        byte[] two = StableZip.write(second);

        assertArrayEquals(one, two);
        assertEquals(StableZip.sha1(one), StableZip.sha1(two));
    }
}
