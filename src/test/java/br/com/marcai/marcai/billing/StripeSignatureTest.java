package br.com.marcai.marcai.billing;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import org.junit.jupiter.api.Test;

class StripeSignatureTest {

    private static final String SECRET = "whsec_teste";
    private static final String PAYLOAD = "{\"type\":\"checkout.session.completed\"}";

    private String header(long ts, String payload) {
        return "t=" + ts + ",v1=" + StripeSignature.hmacHex(SECRET, ts + "." + payload);
    }

    @Test
    void assinaturaValidaPassa() {
        Instant now = Instant.parse("2030-01-01T00:00:00Z");
        assertTrue(StripeSignature.verify(PAYLOAD, header(now.getEpochSecond(), PAYLOAD), SECRET, 300, now));
    }

    @Test
    void corpoAdulteradoFalha() {
        Instant now = Instant.parse("2030-01-01T00:00:00Z");
        String h = header(now.getEpochSecond(), PAYLOAD);
        assertFalse(StripeSignature.verify(PAYLOAD + " ", h, SECRET, 300, now));
    }

    @Test
    void mensagemAntigaFalha() {
        Instant now = Instant.parse("2030-01-01T00:00:00Z");
        String h = header(now.getEpochSecond() - 3600, PAYLOAD);
        assertFalse(StripeSignature.verify(PAYLOAD, h, SECRET, 300, now));
    }

    @Test
    void segredoErradoOuHeaderAusenteFalha() {
        Instant now = Instant.parse("2030-01-01T00:00:00Z");
        assertFalse(StripeSignature.verify(PAYLOAD, header(now.getEpochSecond(), PAYLOAD), "outro", 300, now));
        assertFalse(StripeSignature.verify(PAYLOAD, null, SECRET, 300, now));
    }
}
