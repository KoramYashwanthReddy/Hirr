package com.hyrrapp.modules.referral.reconciliation.dto;

import com.hyrrapp.modules.referral.reconciliation.enums.DiscrepancyInvestigationStatus;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DiscrepancyInvestigationRequest {

    @NotNull(message = "Investigation status is required")
    private DiscrepancyInvestigationStatus status;

    private Long assignedToUserId;

    private String resolutionReason;

    private String notes;
}

