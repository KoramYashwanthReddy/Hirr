package com.hyrrapp.modules.billing.quota.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

import java.math.BigDecimal;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class QuotaEvaluationRequest {

    private Long billingAccountId;
    private Long companyId;
    private Long userId;

    @NotBlank(message = "Metric key is required")
    private String metricKey;

    private String featureKey;

    @Builder.Default
    private BigDecimal requestedQuantity = BigDecimal.valueOf(1.0000);

    private String reservationKey;

    private boolean dryRun;
}
