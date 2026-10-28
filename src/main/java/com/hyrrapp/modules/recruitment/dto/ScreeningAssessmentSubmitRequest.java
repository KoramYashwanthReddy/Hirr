package com.hyrrapp.modules.recruitment.dto;

import com.hyrrapp.modules.recruitment.enums.ScreeningRecommendation;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ScreeningAssessmentSubmitRequest {

    @NotNull(message = "Application ID is required")
    private Long applicationId;

    @Builder.Default
    private List<ScreeningAssessmentItemDto> items = new ArrayList<>();

    private String summaryNotes;

    private ScreeningRecommendation recommendation;

    @Builder.Default
    private Boolean isDraft = false;

    @Builder.Default
    private Boolean requestSecondReview = false;

    private Long secondReviewerId;
}
