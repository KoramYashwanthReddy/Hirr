package com.hyrrapp.modules.webhook.delivery;

import org.junit.jupiter.api.Test;
import java.nio.charset.StandardCharsets;
import static org.junit.jupiter.api.Assertions.assertEquals;

class WebhookSignatureTest {
    @Test void signsExactUtf8BytesWithDocumentedHeader() {
        assertEquals("v1=dc46983557fea127b43af721467eb9b3fde2338fe3e14f51952aa8478c13d355", WebhookSignature.headerValue("secret", "body".getBytes(StandardCharsets.UTF_8)));
    }
}
