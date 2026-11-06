package com.hyrrapp.modules.resumeintelligence.quality.dto;

import com.hyrrapp.modules.resumeintelligence.quality.enums.AssessmentCategory;
import com.hyrrapp.modules.resumeintelligence.quality.enums.CategoryCompletenessStatus;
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
public class CategoryAssessmentResultDto {
    private AssessmentCategory category;
    private String categoryName;
    private CategoryCompletenessStatus status;
    private String statusDisplayName;
    private int score;
    private int maxScore;
    private int passedRulesCount;
    private int failedRulesCount;
    private int skippedRulesCount;
    private int issuesCount;

    @Builder.Default
    private List<QualityIssueDto> issues = new ArrayList<>();

    private String summary;
}

