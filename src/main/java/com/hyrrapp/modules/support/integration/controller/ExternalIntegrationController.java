package com.hyrrapp.modules.support.integration.controller;

import com.hyrrapp.modules.support.integration.contract.EventContractDefinitionDto;
import com.hyrrapp.modules.support.integration.contract.EventContractRegistry;
import com.hyrrapp.modules.support.integration.dto.*;
import com.hyrrapp.modules.support.integration.entity.InboundWebhookRecordEntity;
import com.hyrrapp.modules.support.integration.service.ExternalIntegrationService;
import com.hyrrapp.modules.support.integration.service.InboundWebhookService;
import com.hyrrapp.modules.support.integration.service.IntegrationDashboardService;
import com.hyrrapp.modules.support.integration.service.WebhookDeliveryService;
import com.hyrrapp.modules.support.integration.service.WebhookSubscriptionService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Slf4j
@RestController
@RequestMapping("/api/v1/support/integrations")
@RequiredArgsConstructor
public class ExternalIntegrationController {

    private final ExternalIntegrationService integrationService;
    private final WebhookSubscriptionService subscriptionService;
    private final WebhookDeliveryService deliveryService;
    private final InboundWebhookService inboundWebhookService;
    private final IntegrationDashboardService dashboardService;

    // --- Integration Registry ---

    @PostMapping
    @PreAuthorize("@supportSecurityEvaluator.canManageIntegrations()")
    public ResponseEntity<ExternalIntegrationDto> createIntegration(
            @Valid @RequestBody CreateIntegrationRequest request,
            Authentication authentication) {
        String username = authentication != null ? authentication.getName() : "anonymous";
        ExternalIntegrationDto created = integrationService.createIntegration(request, username);
        return ResponseEntity.ok(created);
    }

    @GetMapping
    @PreAuthorize("@supportSecurityEvaluator.canViewIntegrations()")
    public ResponseEntity<Page<ExternalIntegrationDto>> getIntegrations(
            @RequestParam(required = false) Long tenantId,
            @RequestParam(required = false) String status,
            Pageable pageable) {
        return ResponseEntity.ok(integrationService.getIntegrations(tenantId, status, pageable));
    }

    @GetMapping("/{id}")
    @PreAuthorize("@supportSecurityEvaluator.canViewIntegrations()")
    public ResponseEntity<ExternalIntegrationDto> getIntegrationById(@PathVariable String id) {
        return integrationService.getIntegrationById(id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @PutMapping("/{id}")
    @PreAuthorize("@supportSecurityEvaluator.canManageIntegrations()")
    public ResponseEntity<ExternalIntegrationDto> updateIntegration(
            @PathVariable String id,
            @RequestBody UpdateIntegrationRequest request,
            Authentication authentication) {
        String username = authentication != null ? authentication.getName() : "anonymous";
        return ResponseEntity.ok(integrationService.updateIntegration(id, request, username));
    }

    @PostMapping("/{id}/rotate-secret")
    @PreAuthorize("@supportSecurityEvaluator.canRotateIntegrationSecrets()")
    public ResponseEntity<RotateSecretResponse> rotateSecret(
            @PathVariable String id,
            Authentication authentication) {
        String username = authentication != null ? authentication.getName() : "anonymous";
        return ResponseEntity.ok(integrationService.rotateSecret(id, username));
    }

    @PostMapping("/{id}/revoke")
    @PreAuthorize("@supportSecurityEvaluator.canRevokeIntegration()")
    public ResponseEntity<ExternalIntegrationDto> revokeIntegration(
            @PathVariable String id,
            @RequestParam(defaultValue = "Manual administrative revocation") String reason,
            Authentication authentication) {
        String username = authentication != null ? authentication.getName() : "anonymous";
        return ResponseEntity.ok(integrationService.revokeIntegration(id, reason, username));
    }

    // --- Subscriptions ---

    @PostMapping("/{id}/subscriptions")
    @PreAuthorize("@supportSecurityEvaluator.canManageSubscriptions()")
    public ResponseEntity<WebhookSubscriptionDto> createSubscription(
            @PathVariable String id,
            @Valid @RequestBody CreateSubscriptionRequest request,
            Authentication authentication) {
        String username = authentication != null ? authentication.getName() : "anonymous";
        return ResponseEntity.ok(subscriptionService.createSubscription(id, request, username));
    }

    @GetMapping("/{id}/subscriptions")
    @PreAuthorize("@supportSecurityEvaluator.canViewIntegrations()")
    public ResponseEntity<List<WebhookSubscriptionDto>> getSubscriptionsByIntegration(@PathVariable String id) {
        return ResponseEntity.ok(subscriptionService.getSubscriptionsByIntegrationId(id));
    }

    @GetMapping("/subscriptions/{subscriptionId}")
    @PreAuthorize("@supportSecurityEvaluator.canViewIntegrations()")
    public ResponseEntity<WebhookSubscriptionDto> getSubscriptionById(@PathVariable String subscriptionId) {
        return subscriptionService.getSubscriptionById(subscriptionId)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @PutMapping("/subscriptions/{subscriptionId}")
    @PreAuthorize("@supportSecurityEvaluator.canManageSubscriptions()")
    public ResponseEntity<WebhookSubscriptionDto> updateSubscription(
            @PathVariable String subscriptionId,
            @RequestBody UpdateSubscriptionRequest request,
            Authentication authentication) {
        String username = authentication != null ? authentication.getName() : "anonymous";
        return ResponseEntity.ok(subscriptionService.updateSubscription(subscriptionId, request, username));
    }

    @PostMapping("/subscriptions/{subscriptionId}/pause")
    @PreAuthorize("@supportSecurityEvaluator.canManageSubscriptions()")
    public ResponseEntity<WebhookSubscriptionDto> pauseSubscription(
            @PathVariable String subscriptionId,
            @RequestParam(required = false) String reason,
            Authentication authentication) {
        String username = authentication != null ? authentication.getName() : "anonymous";
        return ResponseEntity.ok(subscriptionService.pauseSubscription(subscriptionId, reason, username));
    }

    @PostMapping("/subscriptions/{subscriptionId}/resume")
    @PreAuthorize("@supportSecurityEvaluator.canManageSubscriptions()")
    public ResponseEntity<WebhookSubscriptionDto> resumeSubscription(
            @PathVariable String subscriptionId,
            Authentication authentication) {
        String username = authentication != null ? authentication.getName() : "anonymous";
        return ResponseEntity.ok(subscriptionService.resumeSubscription(subscriptionId, username));
    }

    @DeleteMapping("/subscriptions/{subscriptionId}")
    @PreAuthorize("@supportSecurityEvaluator.canManageSubscriptions()")
    public ResponseEntity<Void> deleteSubscription(
            @PathVariable String subscriptionId,
            Authentication authentication) {
        String username = authentication != null ? authentication.getName() : "anonymous";
        subscriptionService.deleteSubscription(subscriptionId, username);
        return ResponseEntity.noContent().build();
    }

    // --- Deliveries ---

    @GetMapping("/deliveries")
    @PreAuthorize("@supportSecurityEvaluator.canViewIntegrations()")
    public ResponseEntity<Page<WebhookDeliveryDto>> getDeliveries(
            @RequestParam(required = false) String integrationId,
            @RequestParam(required = false) String eventType,
            @RequestParam(required = false) String status,
            Pageable pageable) {
        return ResponseEntity.ok(deliveryService.getDeliveries(integrationId, eventType, status, pageable));
    }

    @GetMapping("/deliveries/{deliveryId}")
    @PreAuthorize("@supportSecurityEvaluator.canViewIntegrations()")
    public ResponseEntity<WebhookDeliveryDto> getDeliveryById(@PathVariable String deliveryId) {
        return deliveryService.getDeliveryById(deliveryId)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping("/deliveries/{deliveryId}/replay")
    @PreAuthorize("@supportSecurityEvaluator.canReplayWebhookDeliveries()")
    public ResponseEntity<WebhookDeliveryDto> replayDelivery(
            @PathVariable String deliveryId,
            @RequestBody(required = false) ReplayDeliveryRequest request,
            Authentication authentication) {
        String username = authentication != null ? authentication.getName() : "anonymous";
        return ResponseEntity.ok(deliveryService.replayDelivery(deliveryId, request, username));
    }

    // --- Event Contracts & Preview ---

    @GetMapping("/contracts")
    @PreAuthorize("@supportSecurityEvaluator.canViewIntegrations()")
    public ResponseEntity<List<EventContractDefinitionDto>> getEventContracts() {
        return ResponseEntity.ok(EventContractRegistry.getAllContracts());
    }

    @PostMapping("/contracts/preview")
    @PreAuthorize("@supportSecurityEvaluator.canViewIntegrations()")
    public ResponseEntity<PreviewEventResponse> previewPayload(@Valid @RequestBody PreviewEventRequest request) {
        return ResponseEntity.ok(deliveryService.previewPayload(request));
    }

    // --- Inbound Webhook Reception ---

    @PostMapping("/{id}/inbound")
    public ResponseEntity<InboundWebhookResponse> receiveInboundWebhook(
            @PathVariable String id,
            @RequestHeader(value = "X-HirrApp-Signature", required = false) String signature,
            @RequestHeader(value = "X-HirrApp-Timestamp", required = false) Long timestamp,
            @RequestHeader(value = "X-HirrApp-Idempotency-Key", required = false) String idempotencyKeyHeader,
            @RequestParam(value = "idempotencyKey", required = false) String idempotencyKeyParam,
            @RequestBody String payloadJson,
            HttpServletRequest request) {
        String idempotencyKey = idempotencyKeyHeader != null ? idempotencyKeyHeader : idempotencyKeyParam;
        String clientIp = request.getRemoteAddr();
        InboundWebhookResponse response = inboundWebhookService.processInboundWebhook(
                id, signature, timestamp, idempotencyKey, payloadJson, clientIp);

        if ("REJECTED".equals(response.getStatus())) {
            return ResponseEntity.status(401).body(response);
        }
        return ResponseEntity.ok(response);
    }

    @GetMapping("/{id}/inbound-records")
    @PreAuthorize("@supportSecurityEvaluator.canViewIntegrations()")
    public ResponseEntity<Page<InboundWebhookRecordEntity>> getInboundRecords(
            @PathVariable String id,
            Pageable pageable) {
        return ResponseEntity.ok(inboundWebhookService.getInboundRecords(id, pageable));
    }

    // --- Dashboard Metrics ---

    @GetMapping("/dashboard")
    @PreAuthorize("@supportSecurityEvaluator.canViewIntegrations()")
    public ResponseEntity<IntegrationDashboardDto> getDashboard(@RequestParam(required = false) Long tenantId) {
        return ResponseEntity.ok(dashboardService.getDashboardMetrics(tenantId));
    }
}

