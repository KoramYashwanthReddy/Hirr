package com.hyrrapp.search.matchexplanation;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * Granular evidence item representing a single evaluated requirement (Module 68).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MatchEvidenceItemDto {

    private String evidenceId;
    private MatchRequirementCategory category;
    private String requirementRef;
    private String requirementDescription;
    private String candidateEvidenceRef;
    private MatchEvidenceStatus status;
    private String matchingMethod;
    private String explanation;
    private String evidenceSource;
    private LocalDateTime evaluationTimestamp;
    private String configurationVersion;
}

