package dev.vertcode.kiln.pack;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import org.jspecify.annotations.NullMarked;

import dev.vertcode.kiln.config.SourceSettings;

/**
 * Every file of a pack, merged from its sources: a later source wins a path an earlier one has.
 * Paths use {@code /} and never start with one ({@code assets/minecraft/font/default.json}).
 * The contents are read into memory, which a resource pack is small enough for.
 */
@NullMarked
public final class PackTree {

    private static final Set<String> IGNORED = Set.of(".DS_Store", "Thumbs.db", ".gitkeep");
    private static final String MISSING = "source %s does not exist (%s)";

    private final Map<String, byte[]> files;
    private final Map<String, String> origins;

    private PackTree(final Map<String, byte[]> files, final Map<String, String> origins) {
        this.files = files;
        this.origins = origins;
    }

    /**
     * Read and merge the sources.
     *
     * @param sources the layers, first to last
     * @param skipped where to note an optional source that was not there
     * @return the merged tree
     * @throws IOException when a source cannot be read
     */
    public static PackTree read(final List<SourceSettings> sources, final List<String> skipped) throws IOException {
        Map<String, byte[]> files = new TreeMap<>();
        Map<String, String> origins = new TreeMap<>();
        for (SourceSettings source : sources) {
            if (!Files.exists(source.path())) {
                if (source.optional()) {
                    skipped.add(source.label());
                    continue;
                }

                throw new IOException(String.format(MISSING, source.label(), source.path()));
            }

            Map<String, byte[]> layer = source.zip() ? readZip(source.path()) : readFolder(source.path());
            for (Map.Entry<String, byte[]> entry : layer.entrySet()) {
                files.put(entry.getKey(), entry.getValue());
                origins.put(entry.getKey(), source.label());
            }
        }

        return new PackTree(files, origins);
    }

    /**
     * @param files the files by path
     * @return a tree of exactly these files, for tests and generated packs
     */
    public static PackTree of(final Map<String, byte[]> files) {
        Map<String, String> origins = new TreeMap<>();
        for (String path : files.keySet()) {
            origins.put(path, "memory");
        }

        return new PackTree(new TreeMap<>(files), origins);
    }

    /**
     * @param path a path in the pack
     * @return the file's bytes, or empty when the pack has no such file
     */
    public Optional<byte[]> file(final String path) {
        return Optional.ofNullable(this.files.get(path));
    }

    /**
     * @param path a path in the pack
     * @return whether the pack has it
     */
    public boolean has(final String path) {
        return this.files.containsKey(path);
    }

    /**
     * @param path a path in the pack
     * @return the source the file came from, or empty
     */
    public Optional<String> origin(final String path) {
        return Optional.ofNullable(this.origins.get(path));
    }

    /**
     * @return every file by path, sorted
     */
    public Map<String, byte[]> files() {
        return Collections.unmodifiableMap(this.files);
    }

    /**
     * @param prefixes top folders of the pack, such as an overlay's folder
     * @return a copy without the files under any of them
     */
    public PackTree withoutTopFolders(final List<String> prefixes) {
        Map<String, byte[]> kept = new TreeMap<>();
        for (Map.Entry<String, byte[]> entry : this.files.entrySet()) {
            String top = entry.getKey().contains("/") ? entry.getKey().substring(0, entry.getKey().indexOf('/')) : "";
            if (!prefixes.contains(top)) {
                kept.put(entry.getKey(), entry.getValue());
            }
        }

        return new PackTree(kept, this.origins);
    }

    private static Map<String, byte[]> readFolder(final Path folder) throws IOException {
        Map<String, byte[]> files = new TreeMap<>();
        List<Path> paths = new ArrayList<>();
        try (Stream<Path> walk = Files.walk(folder)) {
            walk.filter(Files::isRegularFile).forEach(paths::add);
        }

        for (Path path : paths) {
            if (IGNORED.contains(path.getFileName().toString())) {
                continue;
            }

            String relative = folder.relativize(path).toString().replace('\\', '/');
            files.put(relative, Files.readAllBytes(path));
        }

        return files;
    }

    private static Map<String, byte[]> readZip(final Path zip) throws IOException {
        Map<String, byte[]> files = new TreeMap<>();
        try (InputStream input = Files.newInputStream(zip); ZipInputStream stream = new ZipInputStream(input)) {
            ZipEntry entry;
            while ((entry = stream.getNextEntry()) != null) {
                String name = entry.getName();
                String file = name.contains("/") ? name.substring(name.lastIndexOf('/') + 1) : name;
                if (entry.isDirectory() || IGNORED.contains(file)) {
                    continue;
                }

                files.put(name.startsWith("/") ? name.substring(1) : name, stream.readAllBytes());
            }
        }

        return files;
    }
}
