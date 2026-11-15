package com.hyrrapp.modules.support.quality.dto;

import jakarta.validation.constraints.NotEmpty;
import lombok.*;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RecordCalibrationComparisonRequest {

    private String outcomeNotes;

    @NotEmpty(message = "comparisons must not be empty")
    private List<CriterionComparisonInput> comparisons;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CriterionComparisonInput {
        private String criterionId;
        private String criterionTitle;
        private Long reviewerId;
        private String responseValue;
        private Double awardedPoints;
        private Boolean discrepancyFlag;
    }
}

