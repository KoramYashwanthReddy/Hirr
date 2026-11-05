package com.hyrrapp.search.eligibility;

import com.hyrrapp.search.skillmatching.SkillMatchResponseDto;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * Unified multi-dimensional evaluation response combining Module 66 (Skill Matching)
 * and Module 67 (Candidate Eligibility Matching).
 * <p>
 * Guarantees that Skill Match Score and Eligibility Status remain separately identifiable.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CombinedCandidateEvaluationResponseDto {
    private Long candidateId;
    private Long jobId;
    private String candidateName;
    private String jobTitle;

    // Module 66: Skill Coverage & Traceable Skill Evidence
    private SkillMatchResponseDto skillMatch;

    // Module 67: Experience, Education, Certification & Overall Eligibility
    private CandidateEligibilityResponseDto eligibilityMatch;

    private LocalDateTime evaluationTimestamp;
}

