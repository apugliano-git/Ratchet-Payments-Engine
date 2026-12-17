package com.ratchet.payment.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.HexFormat;

import static org.assertj.core.api.Assertions.assertThat;

class WebhookSignatureVerifierTest {

    private static final String SECRET = "test_secret";
    private static final String PAYLOAD = "{\"type\":\"payment\",\"data\":{\"id\":\"999\"}}";

    private final WebhookSignatureVerifier verifier = new WebhookSignatureVerifier(SECRET, new ObjectMapper());

    @Test
    void acceptsATimestampInMilliseconds() throws Exception {
        assertThat(verify(Instant.now().toEpochMilli())).isTrue();
    }

    @Test
    void acceptsATimestampInSeconds() throws Exception {
        assertThat(verify(Instant.now().getEpochSecond())).isTrue();
    }

    @Test
    void rejectsAnOldTimestampInEitherUnit() throws Exception {
        Instant sixMinutesAgo = Instant.now().minusSeconds(360);

        assertThat(verify(sixMinutesAgo.toEpochMilli())).isFalse();
        assertThat(verify(sixMinutesAgo.getEpochSecond())).isFalse();
    }

    @Test
    void rejectsASignatureMadeWithAnotherSecret() throws Exception {
        long ts = Instant.now().toEpochMilli();

        assertThat(verifier.verifySignature(PAYLOAD, "ts=" + ts + ",v1=" + sign(ts, "other_secret"), "req-1")).isFalse();
    }

    private boolean verify(long ts) throws Exception {
        return verifier.verifySignature(PAYLOAD, "ts=" + ts + ",v1=" + sign(ts, SECRET), "req-1");
    }

    private static String sign(long ts, String secret) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        String manifest = "id:999;request-id:req-1;ts:" + ts + ";";
        return HexFormat.of().formatHex(mac.doFinal(manifest.getBytes(StandardCharsets.UTF_8)));
    }
}
