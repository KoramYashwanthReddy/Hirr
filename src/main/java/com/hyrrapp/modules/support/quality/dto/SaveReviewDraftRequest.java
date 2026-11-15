package com.hyrrapp.modules.support.quality.dto;

import lombok.*;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SaveReviewDraftRequest {

    private String reviewSummary;

    private String reviewerNotes;

    private String resolutionAccuracy;

    private String accuracyNotes;

    private List<CriterionResponseInput> responses;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CriterionResponseInput {
        private String criterionId;
        private String responseValue;
        private Boolean isNotApplicable;
        private String evidenceReference;
        private String evidenceSummary;
        private String reviewerComment;
    }
}

