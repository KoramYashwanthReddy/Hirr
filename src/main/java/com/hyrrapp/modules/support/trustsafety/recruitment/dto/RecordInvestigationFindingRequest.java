package com.hyrrapp.modules.support.trustsafety.recruitment.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RecordInvestigationFindingRequest {

    @NotBlank(message = "Final finding is required")
    private String finalFinding; // INSUFFICIENT_INFORMATION, UNABLE_TO_SUBSTANTIATE, POLICY_CONCERN_IDENTIFIED, VIOLATION_SUBSTANTIATED, REFERRED_FOR_REVIEW, NO_VIOLATION_IDENTIFIED, INCONCLUSIVE

    @NotBlank(message = "Finding rationale is required")
    private String findingRationale;

    private Boolean followUpRequired;

    private String followUpNotes;
}

