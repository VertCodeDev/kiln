package dev.vertcode.kiln.pack;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import dev.vertcode.kiln.config.SourceSettings;

class PackTreeTest {

    @TempDir
    Path folder;

    @Test
    void aLaterSourceWinsAPathBothHave() throws Exception {
        Path common = this.write("common/assets/a.txt", "common");
        this.write("common/assets/only-common.txt", "x");
        this.write("own/assets/a.txt", "own");
        this.write("own/.DS_Store", "junk");

        PackTree tree = PackTree.read(List.of(
            new SourceSettings("common", this.folder.resolve("common"), false, false),
            new SourceSettings("own", this.folder.resolve("own"), false, false)
        ), new ArrayList<>());

        assertEquals("own", new String(tree.file("assets/a.txt").orElseThrow(), StandardCharsets.UTF_8));
        assertEquals("own", tree.origin("assets/a.txt").orElseThrow());
        assertEquals(2, tree.files().size());
        assertFalse(tree.has(".DS_Store"));
        assertEquals(common.getFileName().toString(), "a.txt");
    }

    @Test
    void aMissingOptionalSourceIsSkippedAndARequiredOneFails() throws Exception {
        List<String> skipped = new ArrayList<>();
        PackTree.read(List.of(new SourceSettings("hyperion", this.folder.resolve("nope.zip"), true, true)), skipped);
        assertEquals(List.of("hyperion"), skipped);

        assertThrows(IOException.class, () -> PackTree.read(List.of(new SourceSettings("pack", this.folder.resolve("nope"), false, false)), new ArrayList<>()));
    }

    private Path write(final String path, final String text) throws IOException {
        Path file = this.folder.resolve(path);
        Files.createDirectories(file.getParent());
        return Files.writeString(file, text);
    }
}
