package com.hyrrapp.search.skillmatching;

import lombok.*;

import java.util.List;

/**
 * Request payload for evaluating candidate-to-job skill matching (Module 66).
 * Supports both persistent entity references (jobId, candidateId) and inline skill specifications.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SkillMatchRequest {

    private Long jobId;
    private Long candidateId;

    private List<JobSkillRequirementInputDto> jobSkills;
    private List<CandidateSkillInputDto> candidateSkills;

    private Integer candidateExperienceYears;
    private Integer jobRequiredExperienceYears;
}
