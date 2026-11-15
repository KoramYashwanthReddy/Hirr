package com.hyrrapp.modules.support.integration.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class WebhookDeliveryDto {
    private String deliveryId;
    private String subscriptionId;
    private String integrationId;
    private String eventId;
    private String eventType;
    private String contractVersion;
    private String destinationUrl;
    private String status;
    private Integer httpStatusCode;
    private Long responseDurationMs;
    private Integer attemptCount;
    private Integer maxAttempts;
    private String errorCategory;
    private String safeErrorSummary;
    private Instant deliveredAt;
    private Instant createdAt;
}

