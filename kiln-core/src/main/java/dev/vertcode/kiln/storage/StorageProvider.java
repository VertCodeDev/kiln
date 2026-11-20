package dev.vertcode.kiln.storage;

import java.nio.file.Path;

import org.jspecify.annotations.NullMarked;

import dev.vertcode.kiln.config.Section;

/**
 * Makes a {@link Storage} from the {@code publish.storage:} block of {@code kiln.yml}. Each kind
 * of storage is one provider, named by {@code type:}. A new kind is one more class: register it in
 * {@link StorageProviders}, or list it in
 * {@code META-INF/services/dev.vertcode.kiln.storage.StorageProvider} of a jar on the class path.
 */
@NullMarked
public interface StorageProvider {

    /**
     * @return what {@code type:} names this provider, {@code s3}
     */
    String type();

    /**
     * @param options the {@code publish.storage:} block
     * @param root the project folder, for relative paths
     * @return the storage
     */
    Storage create(Section options, Path root);
}
