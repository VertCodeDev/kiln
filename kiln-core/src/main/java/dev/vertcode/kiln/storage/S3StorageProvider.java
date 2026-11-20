package dev.vertcode.kiln.storage;

import java.nio.file.Path;
import java.util.Optional;

import org.jspecify.annotations.NullMarked;

import dev.vertcode.kiln.config.KilnConfigException;
import dev.vertcode.kiln.config.Section;

/**
 * {@code type: s3}: any S3-compatible bucket: AWS, Cloudflare R2, MinIO, Backblaze B2. The keys
 * never go in {@code kiln.yml}; it names the environment variables that hold them. The endpoint and
 * bucket can come from the environment too, with {@code endpoint-env} and {@code bucket-env}, for a
 * repository that keeps them as CI secrets.
 * <pre>
 * storage:
 *   type: s3
 *   endpoint: https://&lt;account&gt;.r2.cloudflarestorage.com
 *   bucket: vcd-packs
 *   region: auto
 *   access-key-env: KILN_S3_ACCESS_KEY
 *   secret-key-env: KILN_S3_SECRET_KEY
 * </pre>
 */
@NullMarked
public final class S3StorageProvider implements StorageProvider {

    private static final String NO_KEY = "the environment variable %s (publish.storage.%s) is not set";

    @Override
    public String type() {
        return "s3";
    }

    @Override
    public Storage create(final Section options, final Path root) {
        String accessEnv = options.string("access-key-env", "KILN_S3_ACCESS_KEY");
        String secretEnv = options.string("secret-key-env", "KILN_S3_SECRET_KEY");
        String endpoint = valueOrEnv(options, "endpoint");
        String bucket = valueOrEnv(options, "bucket");
        String region = options.string("region", "auto");
        return new S3Storage(endpoint, bucket, region, () -> new SigV4(env(accessEnv, "access-key-env"), env(secretEnv, "secret-key-env"), region));
    }

    private static String valueOrEnv(final Section options, final String key) {
        if (options.has(key + "-env")) {
            return env(options.require(key + "-env"), key + "-env");
        }

        return options.require(key);
    }

    private static String env(final String name, final String setting) {
        return Optional.ofNullable(System.getenv(name))
            .filter(value -> !value.isBlank())
            .orElseThrow(() -> new KilnConfigException(String.format(NO_KEY, name, setting)));
    }
}
