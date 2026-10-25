package com.hyrrapp.recommendation.service;

import com.hyrrapp.recommendation.dto.CompanySkillAnalyticsResponseDto;
import com.hyrrapp.recommendation.dto.SkillMarketTrendDto;
import com.hyrrapp.recommendation.security.RecommendationPrincipal;

import java.util.List;

public interface SkillTrendService {

    List<SkillMarketTrendDto> getTopDemandedSkills(int limit);

    List<SkillMarketTrendDto> getEmergingSkills(int limit);

    CompanySkillAnalyticsResponseDto getCompanySkillAnalytics(RecommendationPrincipal principal, Long companyId);
}
