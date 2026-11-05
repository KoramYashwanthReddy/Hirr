package com.hyrrapp.modules.billing.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.billing.entity.PaymentProviderType;
import com.hyrrapp.modules.billing.webhook.WebhookIngestionResult;
import com.hyrrapp.modules.billing.webhook.WebhookIngestionService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Public ingestion controller for payment provider webhooks.
 * Receives raw HTTP bytes, authenticates provider cryptographic signatures,
 * deduplicates event IDs, and ensures durable persistence before sending HTTP 200 OK.
 */
@RestController
@RequestMapping({"/api/v1/webhooks/payments", "/api/webhooks/payments", "/api/v1/billing/webhooks", "/api/v1/billing/webhooks/payments"})
@RequiredArgsConstructor
@Slf4j
public class PaymentWebhookController {

    private final WebhookIngestionService webhookIngestionService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.hyrrapp.modules.billing.security.abuse.BillingAbuseDetectionEngine abuseDetectionEngine;

    @PostMapping("/razorpay")
    public ResponseEntity<ApiResponse<Map<String, Object>>> handleRazorpayWebhook(
            @RequestBody(required = false) String rawBody,
            @RequestHeader(value = "X-Razorpay-Signature", required = false) String signature,
            @RequestHeader(value = "X-Razorpay-Event-Id", required = false) String headerEventId,
            @RequestHeader(value = "X-Razorpay-Event", required = false) String eventType) {

        log.info("Received Razorpay Webhook Event: {} (signaturePresent: {})", eventType, signature != null);

        WebhookIngestionResult result = webhookIngestionService.ingestWebhook(
                PaymentProviderType.RAZORPAY, rawBody, signature, headerEventId
        );

        Map<String, Object> responseData = new LinkedHashMap<>();
        responseData.put("eventId", result.getEventId());
        responseData.put("providerEventId", result.getProviderEventId());
        responseData.put("status", result.isDuplicate() ? "duplicate" : (result.isAccepted() ? "accepted" : "rejected"));
        responseData.put("message", result.getMessage());

        if (!result.isAccepted()) {
            if (abuseDetectionEngine != null) {
                abuseDetectionEngine.recordWebhookSignatureFailure("0.0.0.0", "/api/v1/billing/webhooks/razorpay", result.getMessage());
            }
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(ApiResponse.error(result.getMessage()));
        }

        return ResponseEntity.ok(ApiResponse.success(result.getMessage(), responseData));
    }

    @PostMapping("/{provider}")
    public ResponseEntity<ApiResponse<Map<String, Object>>> handleGenericProviderWebhook(
            @PathVariable("provider") String providerStr,
            @RequestBody(required = false) String rawBody,
            @RequestHeader(value = "X-Signature", required = false) String signature,
            @RequestHeader(value = "X-Event-Id", required = false) String headerEventId) {

        PaymentProviderType provider;
        try {
            provider = PaymentProviderType.valueOf(providerStr.toUpperCase());
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(ApiResponse.error("Unsupported payment provider: " + providerStr));
        }

        WebhookIngestionResult result = webhookIngestionService.ingestWebhook(provider, rawBody, signature, headerEventId);

        Map<String, Object> responseData = new LinkedHashMap<>();
        responseData.put("eventId", result.getEventId());
        responseData.put("providerEventId", result.getProviderEventId());
        responseData.put("status", result.isDuplicate() ? "duplicate" : (result.isAccepted() ? "accepted" : "rejected"));
        responseData.put("message", result.getMessage());

        if (!result.isAccepted()) {
            if (abuseDetectionEngine != null) {
                abuseDetectionEngine.recordWebhookSignatureFailure("0.0.0.0", "/api/v1/billing/webhooks/razorpay", result.getMessage());
            }
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(ApiResponse.error(result.getMessage()));
        }

        return ResponseEntity.ok(ApiResponse.success(result.getMessage(), responseData));
    }
}
