package com.hyrrapp.modules.support.integration.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ExternalIntegrationDto {
    private String integrationId;
    private String integrationKey;
    private String name;
    private String description;
    private String integrationType;
    private String ownerType;
    private Long tenantId;
    private String status;
    private String signingSecretMasked;
    private String contractVersions;
    private Integer rateLimitPerMinute;
    private Instant lastSuccessfulDeliveryAt;
    private Instant lastFailedDeliveryAt;
    private Integer consecutiveFailures;
    private Instant revokedAt;
    private String revokedBy;
    private String revocationReason;
    private Instant createdAt;
    private Instant updatedAt;
    private String createdBy;
    private String updatedBy;
    private List<WebhookSubscriptionDto> subscriptions;
}

