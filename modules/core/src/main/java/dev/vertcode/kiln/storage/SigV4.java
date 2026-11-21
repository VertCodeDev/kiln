package dev.vertcode.kiln.storage;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.InvalidKeyException;
import java.security.NoSuchAlgorithmException;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import org.jspecify.annotations.NullMarked;

import dev.vertcode.kiln.pack.StableZip;

/**
 * Signs S3 requests with AWS Signature Version 4, the scheme every S3-compatible storage accepts
 * (AWS, Cloudflare R2, MinIO, Backblaze B2). Written out here so Kiln needs no AWS library.
 */
@NullMarked
public final class SigV4 {

    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'");
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("yyyyMMdd");
    private static final String ALGORITHM = "AWS4-HMAC-SHA256";

    private final String accessKey;
    private final String secretKey;
    private final String region;

    /**
     * @param accessKey the access key id
     * @param secretKey the secret access key
     * @param region the region, {@code auto} for R2
     */
    public SigV4(final String accessKey, final String secretKey, final String region) {
        this.accessKey = accessKey;
        this.secretKey = secretKey;
        this.region = region;
    }

    /**
     * Work out the headers a request needs.
     *
     * @param method {@code GET} or {@code PUT}
     * @param uri the full request URI, already encoded
     * @param payload the request body, empty for a GET
     * @param extra other headers to sign, such as {@code content-type}
     * @param time when the request is made
     * @return every header to send, {@code authorization} included
     */
    public Map<String, String> sign(final String method, final URI uri, final byte[] payload, final Map<String, String> extra, final ZonedDateTime time) {
        ZonedDateTime utc = time.withZoneSameInstant(ZoneOffset.UTC);
        String stamp = STAMP.format(utc);
        String day = DAY.format(utc);
        String payloadHash = StableZip.sha256(payload);

        Map<String, String> headers = new TreeMap<>();
        for (Map.Entry<String, String> header : extra.entrySet()) {
            headers.put(header.getKey().toLowerCase(Locale.ROOT), header.getValue().trim());
        }

        String host = uri.getPort() > 0 ? uri.getHost() + ":" + uri.getPort() : uri.getHost();
        headers.put("host", host);
        headers.put("x-amz-content-sha256", payloadHash);
        headers.put("x-amz-date", stamp);

        StringBuilder canonicalHeaders = new StringBuilder();
        for (Map.Entry<String, String> header : headers.entrySet()) {
            canonicalHeaders.append(header.getKey()).append(':').append(header.getValue()).append('\n');
        }

        String signedHeaders = String.join(";", headers.keySet());
        String query = uri.getRawQuery() == null ? "" : uri.getRawQuery();
        String canonicalRequest = method + "\n" + uri.getRawPath() + "\n" + query + "\n" + canonicalHeaders + "\n" + signedHeaders + "\n" + payloadHash;

        String scope = day + "/" + this.region + "/s3/aws4_request";
        String toSign = ALGORITHM + "\n" + stamp + "\n" + scope + "\n" + StableZip.sha256(canonicalRequest.getBytes(StandardCharsets.UTF_8));

        byte[] key = hmac(("AWS4" + this.secretKey).getBytes(StandardCharsets.UTF_8), day);
        key = hmac(key, this.region);
        key = hmac(key, "s3");
        key = hmac(key, "aws4_request");
        String signature = HexFormat.of().formatHex(hmac(key, toSign));

        headers.put("authorization", ALGORITHM + " Credential=" + this.accessKey + "/" + scope + ", SignedHeaders=" + signedHeaders + ", Signature=" + signature);
        headers.remove("host");
        return headers;
    }

    /**
     * @param segment one part of a path
     * @return it encoded the way S3 expects in a request path
     */
    public static String encode(final String segment) {
        StringBuilder encoded = new StringBuilder();
        for (byte value : segment.getBytes(StandardCharsets.UTF_8)) {
            char c = (char) (value & 0xFF);
            if ((c >= 'A' && c <= 'Z') || (c >= 'a' && c <= 'z') || (c >= '0' && c <= '9') || c == '-' || c == '_' || c == '.' || c == '~') {
                encoded.append(c);
            } else {
                encoded.append('%').append(String.format("%02X", value & 0xFF));
            }
        }

        return encoded.toString();
    }

    private static byte[] hmac(final byte[] key, final String data) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(key, "HmacSHA256"));
            return mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
        } catch (final NoSuchAlgorithmException | InvalidKeyException exception) {
            throw new IllegalStateException("HmacSHA256 is not usable on this Java", exception);
        }
    }
}
