package com.hyrrapp.modules.billing.reconciliation.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class SubscriptionReconciliationResultDto {

    private Long companyId;
    private Long subscriptionId;
    private String statusBefore;
    private String statusAfter;
    private String providerStatus;
    private boolean discrepancyFound;
    private String discrepancyType;
    private String actionTaken;
    private LocalDateTime reconciledAt;
    private String correlationId;
    private String message;
}

