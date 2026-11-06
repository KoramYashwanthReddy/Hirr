package com.hyrrapp.modules.resumeintelligence.alignment.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * Module 22: Accurate counts and breakdown of requirement alignment and gaps.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AlignmentGapSummaryDto implements Serializable {

    private static final long serialVersionUID = 1L;

    private int totalRequiredSkills;
    private int requiredDemonstratedCount;
    private int requiredNotDemonstratedCount;

    private int totalPreferredSkills;
    private int preferredDemonstratedCount;
    private int preferredNotDemonstratedCount;

    private int insufficientEvidenceCount;
    private int unresolvedRequirementsCount;

    private Double requiredCoveragePercentage;
    private Double preferredCoveragePercentage;

    private boolean experienceAligned;
    private boolean educationAligned;
    private boolean certificationsAligned;
}

