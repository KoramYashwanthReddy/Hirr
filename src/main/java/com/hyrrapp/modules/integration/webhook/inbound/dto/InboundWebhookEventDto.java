package com.hyrrapp.modules.integration.webhook.inbound.dto;

import com.hyrrapp.modules.integration.webhook.inbound.entity.InboundWebhookEvent;
import com.hyrrapp.modules.integration.webhook.inbound.model.InboundWebhookStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InboundWebhookEventDto {
    private Long id;
    private String eventId;
    private String provider;
    private String tenantId;
    private Long instanceId;
    private String eventType;
    private InboundWebhookStatus status;
    private boolean signatureVerified;
    private String payloadSummary;
    private String errorMessage;
    private LocalDateTime receivedAt;
    private LocalDateTime processedAt;

    public static InboundWebhookEventDto fromEntity(InboundWebhookEvent entity) {
        if (entity == null) return null;
        return InboundWebhookEventDto.builder()
                .id(entity.getId())
                .eventId(entity.getEventId())
                .provider(entity.getProvider())
                .tenantId(entity.getTenantId())
                .instanceId(entity.getInstanceId())
                .eventType(entity.getEventType())
                .status(entity.getStatus())
                .signatureVerified(entity.isSignatureVerified())
                .payloadSummary(entity.getPayloadSummary())
                .errorMessage(entity.getErrorMessage())
                .receivedAt(entity.getReceivedAt())
                .processedAt(entity.getProcessedAt())
                .build();
    }
}
