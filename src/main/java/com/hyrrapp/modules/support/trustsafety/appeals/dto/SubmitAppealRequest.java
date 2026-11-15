package com.hyrrapp.modules.support.trustsafety.appeals.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SubmitAppealRequest {

    @NotNull(message = "Enforcement action ID is required")
    private Long enforcementActionId;

    @NotBlank(message = "Appeal category is required")
    private String appealCategory; // INCORRECT_IDENTIFICATION, FACTUAL_INACCURACY, MISSING_CONTEXT, INCORRECT_POLICY_APPLICATION, NEW_RELEVANT_INFORMATION, PROCEDURAL_CONCERN, OTHER

    @NotBlank(message = "Appeal reason explanation is required")
    @Size(min = 20, max = 4000, message = "Appeal reason must be between 20 and 4000 characters")
    private String appealReason;

    private String supportingContext;

    private String supportingEvidenceReferences;
}

