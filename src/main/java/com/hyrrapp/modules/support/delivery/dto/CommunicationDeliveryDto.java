package com.hyrrapp.modules.support.delivery.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CommunicationDeliveryDto {

    private String id;
    private String communicationId;
    private String channel;
    private String ticketReference;
    private String recipient;
    private DeliveryState status;
    private int attemptCount;
    private int maxAttempts;
    private Instant nextRetryAt;
    private Instant lastAttemptAt;
    private FailureClassification lastFailureClassification;
    private String lastErrorMessage;
    private String providerReference;
    private String providerIdempotencyKey;
    private String tenantId;
    private String correlationId;
    private String recoveryReason;
    private String recoveredBy;
    private Instant createdAt;
    private Instant completedAt;

    @Builder.Default
    private List<DeliveryAttemptRecordDto> attempts = new ArrayList<>();
}

