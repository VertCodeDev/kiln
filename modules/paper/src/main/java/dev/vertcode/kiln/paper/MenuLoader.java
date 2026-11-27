package dev.vertcode.kiln.paper;

import java.io.IOException;

import dev.vertcode.kiln.common.IndexEntry;
import dev.vertcode.kiln.common.IndexReader;
import org.jspecify.annotations.NullMarked;

/**
 * Downloads a pack's {@code menus.json}, found through the index with {@link PackFile}, and reads
 * it. Blocking: call it off the server's threads.
 */
@NullMarked
public final class MenuLoader {

    /** The message when a pack has no menus file. */
    public static final String NO_MENUS = "pack %s has no menus in the index; add menus: to its kiln.yml";

    private final IndexReader reader;

    /**
     * @param reader what downloads the file
     */
    public MenuLoader(final IndexReader reader) {
        this.reader = reader;
    }

    /**
     * @param file the menus file's entry in the index
     * @return the pack's menus
     * @throws IOException when the file cannot be downloaded
     */
    public MenuMarks load(final IndexEntry file) throws IOException {
        return MenuMarks.parse(this.reader.download(file.location()));
    }
}
