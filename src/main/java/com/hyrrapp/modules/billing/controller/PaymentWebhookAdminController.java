package com.hyrrapp.modules.billing.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.billing.entity.PaymentProviderType;
import com.hyrrapp.modules.billing.security.BillingOwnershipGuard;
import com.hyrrapp.modules.billing.webhook.BillingWebhookEventEntity;
import com.hyrrapp.modules.billing.webhook.BillingWebhookEventRepository;
import com.hyrrapp.modules.billing.webhook.WebhookEventProcessingService;
import com.hyrrapp.modules.billing.webhook.WebhookProcessingStatus;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Super Admin operational controller for monitoring, inspecting,
 * and recovering durable payment webhook events.
 */
@RestController
@RequestMapping("/api/super-admin/billing/webhooks")
@RequiredArgsConstructor
@Slf4j
@PreAuthorize("hasAnyRole('SUPER_ADMIN', 'SYSTEM_ADMIN', 'ADMIN')")
public class PaymentWebhookAdminController {

    private final BillingWebhookEventRepository webhookEventRepository;
    private final WebhookEventProcessingService eventProcessingService;
    private final BillingOwnershipGuard billingOwnershipGuard;

    @GetMapping
    public ResponseEntity<ApiResponse<Map<String, Object>>> listWebhookEvents(
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "20") int size,
            @RequestParam(name = "status", required = false) String statusStr,
            @RequestParam(name = "provider", required = false) String providerStr,
            Authentication auth) {

        billingOwnershipGuard.assertSuperAdmin(auth);

        PageRequest pageRequest = PageRequest.of(Math.max(0, page), Math.min(100, Math.max(1, size)), Sort.by(Sort.Direction.DESC, "createdAt"));
        Page<BillingWebhookEventEntity> eventPage;

        if (statusStr != null && !statusStr.isBlank()) {
            WebhookProcessingStatus status = WebhookProcessingStatus.valueOf(statusStr.toUpperCase());
            eventPage = webhookEventRepository.findByStatusOrderByCreatedAtDesc(status, pageRequest);
        } else if (providerStr != null && !providerStr.isBlank()) {
            PaymentProviderType provider = PaymentProviderType.valueOf(providerStr.toUpperCase());
            eventPage = webhookEventRepository.findByProviderOrderByCreatedAtDesc(provider, pageRequest);
        } else {
            eventPage = webhookEventRepository.findAllByOrderByCreatedAtDesc(pageRequest);
        }

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("content", eventPage.getContent());
        data.put("page", eventPage.getNumber());
        data.put("size", eventPage.getSize());
        data.put("totalElements", eventPage.getTotalElements());
        data.put("totalPages", eventPage.getTotalPages());

        return ResponseEntity.ok(ApiResponse.success("Webhook events retrieved successfully", data));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<BillingWebhookEventEntity>> getWebhookEventDetail(
            @PathVariable("id") Long id,
            Authentication auth) {

        billingOwnershipGuard.assertSuperAdmin(auth);

        BillingWebhookEventEntity event = webhookEventRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Webhook event not found with ID: " + id));

        return ResponseEntity.ok(ApiResponse.success("Webhook event details retrieved", event));
    }

    @PostMapping("/{id}/retry")
    public ResponseEntity<ApiResponse<BillingWebhookEventEntity>> retryWebhookEvent(
            @PathVariable("id") Long id,
            Authentication auth) {

        billingOwnershipGuard.assertSuperAdmin(auth);
        String actor = auth != null ? auth.getName() : "superadmin@hyrrapp.com";

        BillingWebhookEventEntity event = webhookEventRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Webhook event not found with ID: " + id));

        BillingWebhookEventEntity retried = eventProcessingService.retryEventManually(event.getEventId(), actor);

        return ResponseEntity.ok(ApiResponse.success("Webhook event manually re-processed", retried));
    }

    @GetMapping("/stats")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getWebhookStats(Authentication auth) {
        billingOwnershipGuard.assertSuperAdmin(auth);

        Map<String, Object> stats = new LinkedHashMap<>();
        long totalEvents = webhookEventRepository.count();
        long accepted = webhookEventRepository.countByStatus(WebhookProcessingStatus.ACCEPTED);
        long processing = webhookEventRepository.countByStatus(WebhookProcessingStatus.PROCESSING);
        long processed = webhookEventRepository.countByStatus(WebhookProcessingStatus.PROCESSED);
        long failed = webhookEventRepository.countByStatus(WebhookProcessingStatus.FAILED);
        long retryScheduled = webhookEventRepository.countByStatus(WebhookProcessingStatus.RETRY_SCHEDULED);
        long deadLettered = webhookEventRepository.countByStatus(WebhookProcessingStatus.DEAD_LETTERED);
        long ignored = webhookEventRepository.countByStatus(WebhookProcessingStatus.IGNORED_UNSUPPORTED);

        stats.put("totalReceivedCount", totalEvents);
        stats.put("acceptedCount", accepted);
        stats.put("processingCount", processing);
        stats.put("totalProcessedCount", processed);
        stats.put("failedCount", failed);
        stats.put("retryScheduledCount", retryScheduled);
        stats.put("deadLetterCount", deadLettered);
        stats.put("ignoredUnsupportedCount", ignored);
        stats.put("signatureVerification", "ACTIVE");
        stats.put("failClosedValidation", "ENABLED");
        stats.put("recentEvents", webhookEventRepository.findTop50ByOrderByCreatedAtDesc());

        return ResponseEntity.ok(ApiResponse.success("Live webhook statistics retrieved", stats));
    }
}
