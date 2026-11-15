package com.hyrrapp.modules.support.delivery.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RecordDeliveryAttemptRequest {

    private String deliveryId;
    private DeliveryState outcomeState;
    private FailureClassification failureClassification;
    private String diagnostics;
    private String providerResponseCode;
    private String providerReference;
    private String correlationId;
}

