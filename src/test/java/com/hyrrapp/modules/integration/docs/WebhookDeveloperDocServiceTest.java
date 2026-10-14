package com.hyrrapp.modules.integration.docs;

import com.hyrrapp.modules.integration.docs.dto.WebhookDeveloperDocDto;
import com.hyrrapp.modules.integration.docs.dto.WebhookSignatureVerifyRequest;
import com.hyrrapp.modules.integration.docs.dto.WebhookSignatureVerifyResponse;
import com.hyrrapp.modules.integration.docs.service.WebhookDeveloperDocService;
import com.hyrrapp.modules.integration.docs.service.impl.WebhookDeveloperDocServiceImpl;
import com.hyrrapp.modules.webhook.delivery.WebhookSignature;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Module 30 — Webhook Developer Documentation & Signature Verification Tests")
class WebhookDeveloperDocServiceTest {

    private WebhookDeveloperDocService webhookDocService;

    @BeforeEach
    void setUp() {
        webhookDocService = new WebhookDeveloperDocServiceImpl();
    }

    @Test
    @DisplayName("Webhook developer specification provides exact headers and delivery rules")
    void testWebhookDocumentationContent() {
        WebhookDeveloperDocDto doc = webhookDocService.getWebhookDocumentation();
        assertNotNull(doc);
        assertEquals("X-Hyrr-Signature", doc.getSignatureHeader());
        assertEquals("HmacSHA256", doc.getSignatureAlgorithm());
        assertEquals("UTF-8 raw HTTP request body bytes", doc.getExactByteEncoding());
        assertNotNull(doc.getStandardHeaders());
        assertTrue(doc.getStandardHeaders().containsKey("X-Hyrr-Signature"));
        assertTrue(doc.getStandardHeaders().containsKey("X-Hyrr-Event-Id"));
        assertTrue(doc.getStandardHeaders().containsKey("X-Hyrr-Delivery-Id"));
        assertTrue(doc.getStandardHeaders().containsKey("X-Hyrr-Event-Type"));

        assertNotNull(doc.getSupportedEvents());
        assertFalse(doc.getSupportedEvents().isEmpty());
        assertTrue(doc.getSupportedEvents().stream().anyMatch(e -> e.getEventType().equals("INTEGRATION_SYNC_COMPLETED")));

        assertNotNull(doc.getVerificationCodeSamples());
        assertTrue(doc.getVerificationCodeSamples().containsKey("Java 21"));
        assertTrue(doc.getVerificationCodeSamples().containsKey("Node.js (JavaScript)"));
        assertTrue(doc.getVerificationCodeSamples().containsKey("Python 3"));
    }

    @Test
    @DisplayName("Exact byte HMAC-SHA256 signature verification succeeds with correct secret")
    void testVerifySignatureSuccess() {
        String secret = "whsec_live_test_secret_key_12345";
        String payload = "{\"eventId\":\"evt_101\",\"eventType\":\"INTEGRATION_SYNC_COMPLETED\",\"data\":{\"records\":50}}";

        // Compute using actual engine
        String expectedHeader = WebhookSignature.headerValue(secret, payload.getBytes(StandardCharsets.UTF_8));

        WebhookSignatureVerifyRequest request = WebhookSignatureVerifyRequest.builder()
                .secret(secret)
                .payload(payload)
                .signatureHeader(expectedHeader)
                .build();

        WebhookSignatureVerifyResponse response = webhookDocService.verifySignature(request);
        assertNotNull(response);
        assertTrue(response.isValid());
        assertEquals(expectedHeader, response.getComputedSignature());
        assertEquals(expectedHeader, response.getProvidedSignature());
        assertEquals("HmacSHA256", response.getAlgorithm());
        assertTrue(response.getMessage().contains("verified"));
    }

    @Test
    @DisplayName("Signature verification fails when payload is altered (tampered body)")
    void testVerifySignatureTamperedPayload() {
        String secret = "whsec_live_test_secret_key_12345";
        String originalPayload = "{\"eventId\":\"evt_101\",\"amount\":100}";
        String tamperedPayload = "{\"eventId\":\"evt_101\",\"amount\":999}";

        String originalSignature = WebhookSignature.headerValue(secret, originalPayload.getBytes(StandardCharsets.UTF_8));

        WebhookSignatureVerifyRequest request = WebhookSignatureVerifyRequest.builder()
                .secret(secret)
                .payload(tamperedPayload)
                .signatureHeader(originalSignature)
                .build();

        WebhookSignatureVerifyResponse response = webhookDocService.verifySignature(request);
        assertNotNull(response);
        assertFalse(response.isValid());
        assertNotEquals(response.getComputedSignature(), response.getProvidedSignature());
        assertTrue(response.getMessage().contains("mismatch"));
    }

    @Test
    @DisplayName("Signature verification handles empty comparison by calculating signature")
    void testCalculateSignatureWithoutComparison() {
        String secret = "whsec_my_secret";
        String payload = "{\"test\":true}";

        WebhookSignatureVerifyRequest request = WebhookSignatureVerifyRequest.builder()
                .secret(secret)
                .payload(payload)
                .signatureHeader(null)
                .build();

        WebhookSignatureVerifyResponse response = webhookDocService.verifySignature(request);
        assertNotNull(response);
        assertTrue(response.isValid());
        assertNotNull(response.getComputedSignature());
        assertTrue(response.getComputedSignature().startsWith("v1="));
    }
}
