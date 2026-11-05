package com.hyrrapp.modules.recommendation.governance.dto;

import com.hyrrapp.modules.recommendation.dto.DeterministicRelevanceScoreDto;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.util.List;

/**
 * Inspection DTO to verify explanation traceability and completeness (Module 32).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ExplanationInspectionDto implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long candidateId;
    private Long jobId;
    private String scoringPolicyVersion;
    private double overallScore;
    private boolean eligible;
    private boolean explanationComplete;
    private int explanationCount;
    private List<String> explanations;
    private List<String> verifiedMatchedSkills;
    private List<String> verifiedMissingSkills;
    private Double experienceDeltaYears;
    private String missingDataNotice;
}

