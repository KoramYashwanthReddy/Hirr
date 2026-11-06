package com.hyrrapp.modules.resumeintelligence.duplicate.dto;

import jakarta.validation.constraints.NotNull;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CandidateReconciliationRequest {

    @NotNull(message = "Canonical target candidate ID is required")
    private Long canonicalCandidateId;

    @NotNull(message = "Merged source candidate ID is required")
    private Long mergedCandidateId;

    private String notes;

    @Builder.Default
    private boolean reconcileApplications = true;

    @Builder.Default
    private boolean reconcileInterviews = true;

    @Builder.Default
    private boolean reconcileDocuments = true;

    @Builder.Default
    private boolean reconcileProfileData = true;

    @NotNull(message = "Explicit confirmation acknowledgment is required")
    private Boolean confirmAcknowledge;
}

