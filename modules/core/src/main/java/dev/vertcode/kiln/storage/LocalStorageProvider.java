package dev.vertcode.kiln.storage;

import java.nio.file.Path;

import org.jspecify.annotations.NullMarked;

import dev.vertcode.kiln.config.Section;

/**
 * {@code type: local}: a folder, such as a server's plugin folder or a web server's document root.
 * <pre>
 * storage:
 *   type: local
 *   folder: ../server/plugins/Kiln/packs
 * </pre>
 */
@NullMarked
public final class LocalStorageProvider implements StorageProvider {

    @Override
    public String type() {
        return "local";
    }

    @Override
    public Storage create(final Section options, final Path root) {
        return new LocalStorage(root.resolve(options.require("folder")).normalize());
    }
}
