package com.hyrrapp.modules.support.trustsafety.recruitment.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class LinkRelatedInvestigationRequest {

    @NotNull(message = "Target investigation ID is required")
    private Long targetInvestigationId;

    @NotBlank(message = "Relationship type is required")
    private String relationshipType; // RELATED_TO, SAME_COMPANY, SAME_JOB, SHARED_REPORT, DUPLICATE_REPORT, FOLLOW_UP, REFERRED_FROM, PARENT_INVESTIGATION

    private String notes;
}

