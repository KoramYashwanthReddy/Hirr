package com.hyrrapp.modules.resumeintelligence.quality.model;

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
public class CategoryAssessmentResult {
    private AssessmentCategory category;
    private String categoryName;
    private CategoryCompletenessStatus status;
    private int score;
    private int maxScore;
    private int passedRulesCount;
    private int failedRulesCount;
    private int skippedRulesCount;
    private int issuesCount;

    @Builder.Default
    private List<QualityIssue> issues = new ArrayList<>();

    private String summary;
}

