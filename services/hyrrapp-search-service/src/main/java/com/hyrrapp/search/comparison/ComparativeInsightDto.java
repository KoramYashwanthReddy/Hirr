package com.hyrrapp.search.comparison;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

/**
 * Factual, evidence-based comparative insight generated from candidate comparison (Module 70).
 * <p>
 * Strictly deterministic and non-subjective; provides evidence without automated hiring decisions.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ComparativeInsightDto {

    private ComparativeInsightType type;
    private ComparisonEvaluationDimension dimension;
    private String title;
    private String description;

    @Builder.Default
    private List<Long> candidateIds = new ArrayList<>();

    @Builder.Default
    private List<String> candidateNames = new ArrayList<>();

    private String evidence;
}

