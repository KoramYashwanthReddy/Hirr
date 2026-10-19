package com.hyrrapp.modules.recommendation.dto.request;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdatePrepChecklistRequest {

    private Boolean reviewedCandidateProfile;
    private Boolean reviewedJobRequirements;
    private Boolean reviewedQuestions;
    private Boolean reviewedRubric;
    private String notes;
    private Boolean markCompleted;
}
