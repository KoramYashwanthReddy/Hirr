package com.hyrrapp.modules.resumeintelligence.alignment.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Module 22: Comprehensive Resume-to-Job Requirement Alignment & Skills Gap Analysis Result.
 * Incorporates Module 18's authoritative match score and explains alignment deterministically.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ResumeJobAlignmentResultDto implements Serializable {

    private static final long serialVersionUID = 1L;

    // Target Requisition
    private Long jobId;
    private String jobTitle;
    private String companyName;
    private String jobLocation;

    // Candidate & Resume Reference
    private Long candidateId;
    private Long documentId;
    private String resumeFilename;
    private Integer resumeVersionNumber;
    private String dataSource; // "RESUME_DOCUMENT" or "CONFIRMED_PROFILE"

    // Authoritative Match Score (Module 18 Integration)
    private Double matchScore; // 0.0 - 100.0 from ExplainableMatchScoringService
    private String compatibilityLevel; // e.g. "STRONG_MATCH", "MODERATE_MATCH"
    private String scoringRuleVersion;
    private String dataCompleteness;
    private boolean isProvisional;

    // Structured Gap Summary
    private AlignmentGapSummaryDto gapSummary;

    // Detailed Alignments
    @Builder.Default
    private List<SkillAlignmentDto> requiredSkillsAlignment = new ArrayList<>();

    @Builder.Default
    private List<SkillAlignmentDto> preferredSkillsAlignment = new ArrayList<>();

    private ExperienceAlignmentDto experienceAlignment;
    private EducationAlignmentDto educationAlignment;
    private CertificationAlignmentDto certificationAlignment;

    // Candidate Guidance & Recommendations
    @Builder.Default
    private List<ImprovementGuidanceDto> improvementGuidance = new ArrayList<>();

    // Warnings & Limitations
    @Builder.Default
    private List<String> warnings = new ArrayList<>();

    private String analysisSummary;
    private String evidenceDisclaimer;
    private LocalDateTime analyzedAt;
}

