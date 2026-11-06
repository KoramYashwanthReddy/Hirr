package com.hyrrapp.modules.resumeintelligence.alignment.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.hyrrapp.modules.resumeintelligence.alignment.enums.AlignmentStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * Module 22: Individual skill requirement alignment against candidate resume/profile data.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class SkillAlignmentDto implements Serializable {

    private static final long serialVersionUID = 1L;

    private String requirementId;
    private Long canonicalSkillId;
    private String skillName;
    private String category;
    private boolean isRequired;
    private AlignmentStatus status;

    private String candidateEvidence;
    private String evidenceSource; // e.g. RESUME_EXTRACTION, CANDIDATE_PROFILE, TAXONOMY_ADJACENCY
    private Double confidenceScore;
    private String rationale;
}

