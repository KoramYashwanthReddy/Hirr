package com.hyrrapp.recommendation.dto;

import com.hyrrapp.recommendation.enums.ReadinessLevel;
import lombok.*;

import java.time.LocalDateTime;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class JobSkillGapAnalysisDto {

    private Long jobId;
    private String jobTitle;
    private String companyName;
    private Long candidateId;
    private Double readinessScore;
    private ReadinessLevel readinessLevel;
    private Double requiredSkillsCoverage;
    private Double preferredSkillsCoverage;
    private List<CandidateSkillDto> matchedRequiredSkills;
    private List<CandidateSkillDto> matchedPreferredSkills;
    private List<String> missingRequiredSkills;
    private List<String> missingPreferredSkills;
    private List<String> partiallySupportedSkills;
    private List<String> additionalCandidateSkills;
    private String experienceAlignment;
    private String explanation;
    private String algorithmVersion;
    private LocalDateTime analyzedAt;
}
