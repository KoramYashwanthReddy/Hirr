package com.hyrrapp.modules.support.technical.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateCaseRelationshipRequest {

    @NotBlank(message = "Target case ID or reference is required")
    private String targetCaseId;

    @NotBlank(message = "Relationship type is required")
    private String relationshipType; // RELATED_TO, DUPLICATE_OF, BLOCKED_BY, BLOCKS, FOLLOW_UP_TO, SAME_SYMPTOM_AS

    private String notes;
}

