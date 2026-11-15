package com.hyrrapp.modules.support.quality.dto;

import jakarta.validation.constraints.NotEmpty;
import lombok.*;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SubmitQualityReviewRequest {

    private String reviewSummary;

    private String reviewerNotes;

    private String resolutionAccuracy; // ACCURATE, PARTIALLY_ACCURATE, INACCURATE, INCONCLUSIVE, NOT_APPLICABLE

    private String accuracyNotes;

    @NotEmpty(message = "responses must not be empty")
    private List<SaveReviewDraftRequest.CriterionResponseInput> responses;
}

