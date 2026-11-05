package com.hyrrapp.modules.billing.reconciliation.dto;

import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TargetedReconciliationRequest {

    @NotNull(message = "Company ID must not be null")
    private Long companyId;

    private Long subscriptionId;

    @Builder.Default
    private boolean dryRun = false;

    @Builder.Default
    private boolean forceRefresh = false;

    private String correlationId;
}

