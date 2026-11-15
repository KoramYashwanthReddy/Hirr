package com.hyrrapp.modules.support.delivery.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DeliveryAttemptRecordDto {

    private String attemptId;
    private String deliveryId;
    private int attemptNumber;
    private Instant startedAt;
    private Instant completedAt;
    private DeliveryState outcomeState;
    private FailureClassification failureClassification;
    private String sanitizedDiagnostics;
    private String providerResponseCode;
    private String correlationId;
}

