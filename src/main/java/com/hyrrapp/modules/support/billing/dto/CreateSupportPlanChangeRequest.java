package com.hyrrapp.modules.support.billing.dto;

import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateSupportPlanChangeRequest {

    @NotNull(message = "Subscription ID is required")
    private Long subscriptionId;

    private Long billingCaseId;

    @NotNull(message = "Target Plan ID is required")
    private Long targetPlanId;

    @Builder.Default
    private String changeTiming = "IMMEDIATE"; // IMMEDIATE, NEXT_BILLING_CYCLE, SCHEDULED

    private LocalDateTime requestedEffectiveDate;

    private String customerReason;

    private String supportNotes;
}
