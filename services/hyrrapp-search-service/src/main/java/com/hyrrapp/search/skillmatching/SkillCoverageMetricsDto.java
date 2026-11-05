package com.hyrrapp.search.skillmatching;

import lombok.*;

/**
 * Deterministic quantitative coverage metrics for required and preferred skills (Module 66).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SkillCoverageMetricsDto {

    private int totalRequiredSkills;
    private int matchedRequiredSkills;
    private int missingRequiredSkills;
    private double requiredSkillCoverage; // Percentage (0.0 - 100.0)

    private int totalPreferredSkills;
    private int matchedPreferredSkills;
    private int missingPreferredSkills;
    private double preferredSkillCoverage; // Percentage (0.0 - 100.0)

    private double compositeScore; // Configurable weighted score: (req * 0.7) + (pref * 0.3)
}
