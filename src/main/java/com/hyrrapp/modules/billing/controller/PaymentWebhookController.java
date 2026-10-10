package com.hyrrapp.modules.billing.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.billing.service.SuperAdminBillingService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/webhooks/payments")
@RequiredArgsConstructor
@Slf4j
public class PaymentWebhookController {

    private final SuperAdminBillingService billingService;

    @PostMapping("/razorpay")
    public ResponseEntity<ApiResponse<Map<String, Object>>> handleRazorpayWebhook(
            @RequestBody String rawBody,
            @RequestHeader(value = "X-Razorpay-Signature", required = false) String signature,
            @RequestHeader(value = "X-Razorpay-Event", required = false) String eventType) {

        log.info("Received Razorpay Webhook Event: {}", eventType);
        Map<String, Object> result = billingService.processWebhook(rawBody, signature, eventType);

        if ("rejected".equals(result.get("status"))) {
            return ResponseEntity.badRequest().body(ApiResponse.error("Invalid webhook signature"));
        }

        return ResponseEntity.ok(ApiResponse.success("Webhook processed successfully", result));
    }
}
