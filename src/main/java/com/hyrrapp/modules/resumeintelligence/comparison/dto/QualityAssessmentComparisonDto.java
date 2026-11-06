package com.hyrrapp.modules.resumeintelligence.comparison.dto;

import com.hyrrapp.modules.resumeintelligence.comparison.enums.ChangeCategory;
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
public class QualityAssessmentComparisonDto {

    private boolean comparable;
    private String comparabilityReason;
    private Integer baselineScore;
    private Integer comparisonScore;
    private Integer scoreDelta;
    private Integer baselineCompleteness;
    private Integer comparisonCompleteness;
    private Integer completenessDelta;
    private String baselineRuleSetVersion;
    private String comparisonRuleSetVersion;
    private ChangeCategory changeCategory;

    @Builder.Default
    private List<String> newlyIntroducedIssues = new ArrayList<>();

    @Builder.Default
    private List<String> resolvedIssues = new ArrayList<>();

    @Builder.Default
    private List<String> persistentIssues = new ArrayList<>();
}

