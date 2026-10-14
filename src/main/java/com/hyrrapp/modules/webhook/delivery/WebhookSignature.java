package com.hyrrapp.modules.webhook.delivery;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.util.HexFormat;

public final class WebhookSignature {
    private WebhookSignature() { }
    public static String headerValue(String secret, byte[] exactBody) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return "v1=" + HexFormat.of().formatHex(mac.doFinal(exactBody));
        } catch (Exception ex) {
            throw new IllegalStateException("Webhook signing failed", ex);
        }
    }
}
