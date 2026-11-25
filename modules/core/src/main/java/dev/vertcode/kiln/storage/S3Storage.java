package dev.vertcode.kiln.storage;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.ZonedDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;

import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/**
 * A bucket on an S3-compatible storage, addressed by path ({@code endpoint/bucket/key}), which
 * every provider supports. The signer is made on first use, so {@code kiln build} works without
 * keys and only a publish asks for them.
 */
@NullMarked
public final class S3Storage implements Storage {

    private static final String FAILED = "%s %s answered %d: %s";

    private final String endpoint;
    private final String bucket;
    private final String region;
    private final Supplier<SigV4> signer;
    private final @Nullable String acl;
    private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(15)).build();

    /**
     * @param endpoint the storage's address, {@code https://...r2.cloudflarestorage.com}
     * @param bucket the bucket's name
     * @param region the region, {@code auto} for R2
     * @param signer makes the request signer, asked on the first request
     */
    public S3Storage(final String endpoint, final String bucket, final String region, final Supplier<SigV4> signer) {
        this(endpoint, bucket, region, signer, null);
    }

    /**
     * @param endpoint the storage's address, {@code https://...r2.cloudflarestorage.com}
     * @param bucket the bucket's name
     * @param region the region, {@code auto} for R2
     * @param signer makes the request signer, asked on the first request
     * @param acl the canned ACL every upload gets ({@code public-read} for a store that only lets
     *     files, not buckets, be public, such as some S3 hosts), or {@code null} for none
     */
    public S3Storage(final String endpoint, final String bucket, final String region, final Supplier<SigV4> signer, final @Nullable String acl) {
        this.endpoint = endpoint.endsWith("/") ? endpoint.substring(0, endpoint.length() - 1) : endpoint;
        this.bucket = bucket;
        this.region = region;
        this.signer = signer;
        this.acl = acl == null || acl.isBlank() ? null : acl.trim();
    }

    @Override
    public void put(final String key, final byte[] bytes, final String contentType) throws IOException {
        URI uri = this.uri(key);
        Map<String, String> extra = new HashMap<>(Map.of("content-type", contentType));
        if (this.acl != null) {
            extra.put("x-amz-acl", this.acl);
        }
        Map<String, String> headers = this.signer.get().sign("PUT", uri, bytes, extra, ZonedDateTime.now());
        HttpRequest.Builder request = HttpRequest.newBuilder(uri).timeout(Duration.ofMinutes(5)).PUT(HttpRequest.BodyPublishers.ofByteArray(bytes));
        headers.forEach(request::header);
        HttpResponse<String> response = this.send(request.build());
        if (response.statusCode() / 100 != 2) {
            throw new IOException(String.format(FAILED, "PUT", key, response.statusCode(), response.body()));
        }
    }

    @Override
    public Optional<byte[]> get(final String key) throws IOException {
        URI uri = this.uri(key);
        Map<String, String> headers = this.signer.get().sign("GET", uri, new byte[0], Map.of(), ZonedDateTime.now());
        HttpRequest.Builder request = HttpRequest.newBuilder(uri).timeout(Duration.ofMinutes(1)).GET();
        headers.forEach(request::header);
        try {
            HttpResponse<byte[]> response = this.client.send(request.build(), HttpResponse.BodyHandlers.ofByteArray());
            if (response.statusCode() == 404) {
                return Optional.empty();
            }

            if (response.statusCode() / 100 != 2) {
                throw new IOException(String.format(FAILED, "GET", key, response.statusCode(), new String(response.body())));
            }

            return Optional.of(response.body());
        } catch (final InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IOException("interrupted while reading " + key, exception);
        }
    }

    @Override
    public String describe() {
        return "s3 " + this.bucket + " at " + this.endpoint + " (" + this.region + (this.acl == null ? "" : ", " + this.acl) + ")";
    }

    private URI uri(final String key) {
        StringBuilder path = new StringBuilder("/").append(SigV4.encode(this.bucket));
        for (String segment : key.split("/")) {
            path.append('/').append(SigV4.encode(segment));
        }

        return URI.create(this.endpoint + path);
    }

    private HttpResponse<String> send(final HttpRequest request) throws IOException {
        try {
            return this.client.send(request, HttpResponse.BodyHandlers.ofString());
        } catch (final InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IOException("interrupted while uploading", exception);
        }
    }
}
