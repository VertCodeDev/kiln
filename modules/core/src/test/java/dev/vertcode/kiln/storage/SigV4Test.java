package dev.vertcode.kiln.storage;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.net.URI;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.Map;

import org.junit.jupiter.api.Test;

class SigV4Test {

    @Test
    void signsTheGetObjectExampleFromTheAwsDocumentation() {
        SigV4 signer = new SigV4("AKIAIOSFODNN7EXAMPLE", "wJalrXUtnFEMI/K7MDENG/bPxRfiCYEXAMPLEKEY", "us-east-1");
        Map<String, String> headers = signer.sign(
            "GET",
            URI.create("https://examplebucket.s3.amazonaws.com/test.txt"),
            new byte[0],
            Map.of("Range", "bytes=0-9"),
            ZonedDateTime.of(2013, 5, 24, 0, 0, 0, 0, ZoneOffset.UTC)
        );

        assertEquals(
            "AWS4-HMAC-SHA256 Credential=AKIAIOSFODNN7EXAMPLE/20130524/us-east-1/s3/aws4_request, "
                + "SignedHeaders=host;range;x-amz-content-sha256;x-amz-date, "
                + "Signature=f0e8bdb87c964420e857bd35b5d6ed310bd44f0170aba48dd91039c6036bdb41",
            headers.get("authorization")
        );
    }

    @Test
    void encodesSpacesAndKeepsSafeCharacters() {
        assertEquals("a%20b-c_d.e~f", SigV4.encode("a b-c_d.e~f"));
    }
}
