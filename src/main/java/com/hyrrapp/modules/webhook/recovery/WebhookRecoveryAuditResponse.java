package com.hyrrapp.modules.webhook.recovery;
import java.time.LocalDateTime;
public record WebhookRecoveryAuditResponse(String deliveryId, Long endpointId, String action, String outcome, String failureCode, String detail, LocalDateTime createdAt) { static WebhookRecoveryAuditResponse from(WebhookRecoveryAudit a) { return new WebhookRecoveryAuditResponse(a.getDeliveryId(), a.getEndpointId(), a.getAction(), a.getOutcome(), a.getFailureCode(), a.getDetail(), a.getCreatedAt()); } }
