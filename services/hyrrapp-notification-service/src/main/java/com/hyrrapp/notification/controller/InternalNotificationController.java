package com.hyrrapp.notification.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.communication.InternalTenantContext;
import com.hyrrapp.notification.dto.CreateNotificationCommand;
import com.hyrrapp.notification.dto.NotificationDispatchRequest;
import com.hyrrapp.notification.dto.NotificationResponse;
import com.hyrrapp.notification.dto.PolicyDecisionResponse;
import com.hyrrapp.notification.dto.PolicyEvaluationRequest;
import com.hyrrapp.notification.dto.WebhookDispatchRequest;
import com.hyrrapp.notification.delivery.EmailDeliveryRequest;
import com.hyrrapp.notification.delivery.EmailDeliveryResult;
import com.hyrrapp.notification.delivery.EmailDeliveryService;
import com.hyrrapp.notification.delivery.EmailSuppressionAndRecoveryService;
import com.hyrrapp.notification.delivery.EmailSuppressionAndRecoveryService.ProviderWebhookPayload;
import com.hyrrapp.notification.delivery.EmailSuppressionAndRecoveryService.WebhookProcessingResult;
import com.hyrrapp.notification.delivery.SenderAuthenticationAndDnsVerifier;
import com.hyrrapp.notification.delivery.SenderAuthenticationAndDnsVerifier.DomainAuthenticationReport;
import com.hyrrapp.notification.email.EmailRenderRequest;
import com.hyrrapp.notification.email.EmailRenderResult;
import com.hyrrapp.notification.email.EmailTemplateRenderingEngine;
import com.hyrrapp.notification.entity.NotificationEvent;
import com.hyrrapp.notification.entity.WebhookDeliveryRecord;
import com.hyrrapp.notification.service.NotificationDeliveryService;
import com.hyrrapp.notification.service.NotificationPolicyService;
import com.hyrrapp.notification.service.NotificationService;
import com.hyrrapp.notification.workflow.AccountRecoveryAndVerificationWorkflowService;
import com.hyrrapp.notification.workflow.AccountRecoveryAndVerificationWorkflowService.PasswordResetAntiEnumerationResponse;
import com.hyrrapp.notification.workflow.AccountRecoveryAndVerificationWorkflowService.PasswordResetWorkflowRequest;
import com.hyrrapp.notification.workflow.EmailWorkflowExecutionResult;
import com.hyrrapp.notification.workflow.EmailWorkflowTriggerRequest;
import com.hyrrapp.notification.workflow.NotificationEmailWorkflowOrchestrator;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping({"/internal/notifications", "/internal/v1/notifications"})
@RequiredArgsConstructor
public class InternalNotificationController {

    private final NotificationDeliveryService deliveryService;
    private final NotificationService notificationService;
    private final NotificationPolicyService policyService;
    private final EmailTemplateRenderingEngine emailRenderingEngine;
    private final NotificationEmailWorkflowOrchestrator workflowOrchestrator;
    private final AccountRecoveryAndVerificationWorkflowService accountRecoveryWorkflowService;
    private final EmailDeliveryService emailDeliveryService;
    private final EmailSuppressionAndRecoveryService suppressionAndRecoveryService;
    private final SenderAuthenticationAndDnsVerifier senderAuthenticationVerifier;

    @PostMapping("/dispatch")
    public ResponseEntity<ApiResponse<NotificationEvent>> dispatchInternal(
            @Valid @RequestBody NotificationDispatchRequest request) {
        NotificationEvent event = deliveryService.dispatchNotification(request);
        return ResponseEntity.ok(ApiResponse.success("Notification dispatched successfully", event));
    }

    @PostMapping("/create")
    public ResponseEntity<ApiResponse<NotificationResponse>> createInternal(
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKeyHeader,
            @RequestHeader(value = "X-Idempotency-Key", required = false) String xIdempotencyKeyHeader,
            @RequestHeader(value = "X-Correlation-ID", required = false) String correlationIdHeader,
            @Valid @RequestBody CreateNotificationCommand command) {
        if (command.getTenantId() == null && InternalTenantContext.getCompanyId() != null) {
            command.setTenantId(InternalTenantContext.getCompanyId());
        }
        if (!StringUtils.hasText(command.getIdempotencyKey())) {
            if (StringUtils.hasText(idempotencyKeyHeader)) {
                command.setIdempotencyKey(idempotencyKeyHeader.trim());
            } else if (StringUtils.hasText(xIdempotencyKeyHeader)) {
                command.setIdempotencyKey(xIdempotencyKeyHeader.trim());
            }
        }
        if (!StringUtils.hasText(command.getCorrelationId()) && StringUtils.hasText(correlationIdHeader)) {
            command.setCorrelationId(correlationIdHeader.trim());
        }
        NotificationResponse response = notificationService.createNotification(command);
        return ResponseEntity.ok(ApiResponse.success("Notification created successfully", response));
    }

    @PostMapping("/webhook")
    public ResponseEntity<ApiResponse<WebhookDeliveryRecord>> dispatchWebhookInternal(
            @Valid @RequestBody WebhookDispatchRequest request) {
        WebhookDeliveryRecord record = deliveryService.dispatchWebhook(request);
        return ResponseEntity.ok(ApiResponse.success("Webhook dispatched successfully", record));
    }

    @PostMapping("/policy-evaluate")
    public ResponseEntity<ApiResponse<PolicyDecisionResponse>> evaluatePolicyInternal(
            @RequestHeader(value = "X-Correlation-ID", required = false) String correlationIdHeader,
            @Valid @RequestBody PolicyEvaluationRequest request) {
        if (request.getCallerTenantId() == null && InternalTenantContext.getCompanyId() != null) {
            request.setCallerTenantId(InternalTenantContext.getCompanyId());
        }
        if (!StringUtils.hasText(request.getCorrelationId()) && StringUtils.hasText(correlationIdHeader)) {
            request.setCorrelationId(correlationIdHeader.trim());
        }
        PolicyDecisionResponse decision = policyService.evaluate(request);
        return ResponseEntity.ok(ApiResponse.success("Notification policy evaluated successfully", decision));
    }

    @PostMapping("/email-render-preview")
    public ResponseEntity<ApiResponse<EmailRenderResult>> renderEmailPreviewInternal(
            @RequestBody EmailRenderRequest request) {
        EmailRenderResult result = emailRenderingEngine.render(request);
        return ResponseEntity.ok(ApiResponse.success("Email template rendered successfully without delivery side effects", result));
    }

    @GetMapping("/workflows/catalog")
    public ResponseEntity<ApiResponse<List<Map<String, Object>>>> getEmailWorkflowCatalogInternal() {
        List<Map<String, Object>> catalog = workflowOrchestrator.getCanonicalWorkflowCatalog();
        return ResponseEntity.ok(ApiResponse.success("Canonical Module 20 email workflow catalog retrieved", catalog));
    }

    @PostMapping("/workflows/trigger")
    public ResponseEntity<ApiResponse<EmailWorkflowExecutionResult>> triggerEmailWorkflowInternal(
            @RequestHeader(value = "X-Correlation-ID", required = false) String correlationIdHeader,
            @RequestHeader(value = "X-Forwarded-Host", required = false) String forwardedHostHeader,
            @Valid @RequestBody EmailWorkflowTriggerRequest request) {
        if (request.getTenantId() == null && InternalTenantContext.getCompanyId() != null) {
            request.setTenantId(InternalTenantContext.getCompanyId());
        }
        if (!StringUtils.hasText(request.getCorrelationId()) && StringUtils.hasText(correlationIdHeader)) {
            request.setCorrelationId(correlationIdHeader.trim());
        }
        if (!StringUtils.hasText(request.getUntrustedHostHeader()) && StringUtils.hasText(forwardedHostHeader)) {
            request.setUntrustedHostHeader(forwardedHostHeader.trim());
        }
        EmailWorkflowExecutionResult result = workflowOrchestrator.executeWorkflow(request);
        return ResponseEntity.ok(ApiResponse.success("Email workflow executed successfully", result));
    }

    @PostMapping("/workflows/password-reset-request")
    public ResponseEntity<ApiResponse<PasswordResetAntiEnumerationResponse>> requestPasswordResetWorkflowInternal(
            @RequestHeader(value = "X-Correlation-ID", required = false) String correlationIdHeader,
            @RequestBody PasswordResetWorkflowRequest request) {
        if (!StringUtils.hasText(request.getCorrelationId()) && StringUtils.hasText(correlationIdHeader)) {
            request.setCorrelationId(correlationIdHeader.trim());
        }
        PasswordResetAntiEnumerationResponse response =
                accountRecoveryWorkflowService.requestPasswordResetAntiEnumeration(request);
        return ResponseEntity.ok(ApiResponse.success(response.getPublicMessage(), response));
    }

    @PostMapping("/email-delivery/submit")
    public ResponseEntity<ApiResponse<EmailDeliveryResult>> submitEmailDeliveryInternal(
            @RequestHeader(value = "X-Correlation-ID", required = false) String correlationIdHeader,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKeyHeader,
            @RequestBody EmailDeliveryRequest request) {
        if (request.getTenantId() == null && InternalTenantContext.getCompanyId() != null) {
            request.setTenantId(InternalTenantContext.getCompanyId());
        }
        if (!StringUtils.hasText(request.getCorrelationId()) && StringUtils.hasText(correlationIdHeader)) {
            request.setCorrelationId(correlationIdHeader.trim());
        }
        if (!StringUtils.hasText(request.getIdempotencyKey()) && StringUtils.hasText(idempotencyKeyHeader)) {
            request.setIdempotencyKey(idempotencyKeyHeader.trim());
        }
        EmailDeliveryResult result = emailDeliveryService.submitDelivery(request);
        return ResponseEntity.ok(ApiResponse.success("Email delivery request processed", result));
    }

    @GetMapping("/email-delivery/{id}/status")
    public ResponseEntity<ApiResponse<EmailDeliveryResult>> getEmailDeliveryStatusInternal(
            @PathVariable Long id) {
        Long callerTenantId = InternalTenantContext.getCompanyId();
        boolean isGlobalCall = callerTenantId == null;
        EmailDeliveryResult result = emailDeliveryService.getDeliveryStatus(id, callerTenantId, isGlobalCall);
        return ResponseEntity.ok(ApiResponse.success("Email delivery status retrieved", result));
    }

    @GetMapping("/email-delivery/health")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getEmailDeliveryHealthInternal() {
        return ResponseEntity.ok(ApiResponse.success(
                "Email delivery operational health retrieved",
                emailDeliveryService.getDeliveryOperationalHealth()));
    }

    @GetMapping("/email-delivery/dns-auth-status")
    public ResponseEntity<ApiResponse<DomainAuthenticationReport>> getEmailDnsAuthStatusInternal() {
        return ResponseEntity.ok(ApiResponse.success(
                "Sender domain SPF/DKIM/DMARC authentication report generated",
                senderAuthenticationVerifier.inspectLiveDomainAuthentication()));
    }

    @PostMapping("/email-delivery/webhooks")
    public ResponseEntity<ApiResponse<WebhookProcessingResult>> processEmailDeliveryWebhookInternal(
            @RequestHeader(value = "X-HirrApp-Webhook-Signature", required = false) String signatureHeader,
            @RequestHeader(value = "X-HirrApp-Webhook-Timestamp", required = false) String timestampHeader,
            @RequestHeader(value = "X-HirrApp-Webhook-Event-Id", required = false) String eventIdHeader,
            @RequestBody ProviderWebhookPayload payload) {
        WebhookProcessingResult result = suppressionAndRecoveryService.processAuthenticatedWebhook(
                payload, signatureHeader, timestampHeader, eventIdHeader);
        return ResponseEntity.ok(ApiResponse.success("Provider delivery webhook processed", result));
    }

    @PostMapping("/email-delivery/{id}/recover")
    public ResponseEntity<ApiResponse<EmailDeliveryResult>> recoverEmailDeliveryInternal(
            @PathVariable Long id) {
        EmailDeliveryResult result = emailDeliveryService.attemptSafeDeliveryRecovery(id, null, null);
        return ResponseEntity.ok(ApiResponse.success("Email delivery recovery attempt processed", result));
    }
}
