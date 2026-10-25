package com.hyrrapp.recommendation.dto;

import lombok.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CompanySkillAnalyticsResponseDto {

    private Long companyId;
    private int activeJobCount;
    private List<String> topCompanyRequiredSkills;
    private List<String> topCompanyPreferredSkills;
    private Map<String, Integer> commonApplicantSkillGaps;
    private Double averageCandidateMatchScore;
    private Double companyRecommendationConversionRate;
    private LocalDateTime generatedAt;
}
