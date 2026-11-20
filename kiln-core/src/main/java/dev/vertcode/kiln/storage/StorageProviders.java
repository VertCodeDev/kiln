package dev.vertcode.kiln.storage;

import java.nio.file.Path;
import java.util.Map;
import java.util.ServiceLoader;
import java.util.TreeMap;

import org.jspecify.annotations.NullMarked;

import dev.vertcode.kiln.config.KilnConfigException;
import dev.vertcode.kiln.config.Section;

/**
 * Every storage provider Kiln knows: the built-in ones and any a jar on the class path adds.
 */
@NullMarked
public final class StorageProviders {

    private static final String UNKNOWN = "publish.storage.type %s is not a storage Kiln knows; it knows %s";

    private StorageProviders() {
    }

    /**
     * @return every provider by its type
     */
    public static Map<String, StorageProvider> all() {
        Map<String, StorageProvider> providers = new TreeMap<>();
        for (StorageProvider provider : new StorageProvider[] {new LocalStorageProvider(), new S3StorageProvider()}) {
            providers.put(provider.type(), provider);
        }

        for (StorageProvider provider : ServiceLoader.load(StorageProvider.class)) {
            providers.put(provider.type(), provider);
        }

        return providers;
    }

    /**
     * @param options the {@code publish.storage:} block
     * @param root the project folder
     * @return the storage it describes
     */
    public static Storage create(final Section options, final Path root) {
        String type = options.require("type");
        Map<String, StorageProvider> providers = all();
        StorageProvider provider = providers.get(type);
        if (provider == null) {
            throw new KilnConfigException(String.format(UNKNOWN, type, String.join(", ", providers.keySet())));
        }

        return provider.create(options, root);
    }
}
