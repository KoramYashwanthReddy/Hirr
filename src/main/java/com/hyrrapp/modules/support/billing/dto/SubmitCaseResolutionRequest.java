package com.hyrrapp.modules.support.billing.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SubmitCaseResolutionRequest {

    @NotBlank(message = "Resolution summary is required")
    private String resolutionSummary;

    private String resolutionCategory;

    private String expectedCustomerOutcome;

    private Long transactionId;

    private Long refundId;

    private Long disputeId;

    private Long subscriptionId;

    private Long reconciliationId;
}
