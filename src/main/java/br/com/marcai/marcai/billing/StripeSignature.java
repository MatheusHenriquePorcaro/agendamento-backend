package br.com.marcai.marcai.billing;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * Confere se o webhook veio mesmo do Stripe. Sem isso, qualquer pessoa poderia
 * chamar /api/billing/webhook e marcar a própria conta como "paga".
 * Formato do header: "t=timestamp,v1=assinatura" (HMAC-SHA256 de "timestamp.corpo").
 */
public final class StripeSignature {

    private StripeSignature() {}

    public static boolean verify(String payload, String header, String secret, long toleranceSeconds, Instant now) {
        if (payload == null || header == null || secret == null || secret.isBlank()) return false;

        String timestamp = null;
        List<String> signatures = new ArrayList<>();
        for (String part : header.split(",")) {
            String[] kv = part.trim().split("=", 2);
            if (kv.length != 2) continue;
            if (kv[0].equals("t")) timestamp = kv[1];
            else if (kv[0].equals("v1")) signatures.add(kv[1]);
        }
        if (timestamp == null || signatures.isEmpty()) return false;

        long ts;
        try {
            ts = Long.parseLong(timestamp);
        } catch (NumberFormatException e) {
            return false;
        }
        // rejeita mensagens antigas (proteção contra replay)
        if (Math.abs(now.getEpochSecond() - ts) > toleranceSeconds) return false;

        String expected = hmacHex(secret, timestamp + "." + payload);
        for (String sig : signatures) {
            // comparação em tempo constante
            if (MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8), sig.getBytes(StandardCharsets.UTF_8))) {
                return true;
            }
        }
        return false;
    }

    static String hmacHex(String secret, String data) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return HexFormat.of().formatHex(mac.doFinal(data.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }
}
