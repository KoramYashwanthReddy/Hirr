package com.hyrrapp.modules.user.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.user.dto.analytics.*;

public interface ProfileAnalyticsService {

    /**
     * Retrieves private, actionable profile health insights for a candidate.
     */
    CandidateProfileHealthDto getCandidateProfileHealth(Long targetUserId, UserPrincipal principal);

    /**
     * Retrieves comprehensive section-by-section completeness insights with weighted scoring.
     */
    CandidateCompletenessInsightsDto getCandidateCompleteness(Long targetUserId, UserPrincipal principal);

    /**
     * Retrieves actionable, rule-based optimization recommendations tiered by subscription (Basic vs Advanced).
     */
    ProfileOptimizationReportDto getProfileOptimizationRecommendations(Long targetUserId, UserPrincipal principal);

    /**
     * Analyzes consistency between uploaded resume document and structured profile records.
     */
    ResumeProfileConsistencyDto getResumeConsistencyAnalysis(Long targetUserId, UserPrincipal principal);

    /**
     * Retrieves authentic profile view analytics with timeframe and viewer company details tiered by plan.
     */
    ProfileViewsAnalyticsDto getProfileViewAnalytics(Long targetUserId, UserPrincipal principal);

    /**
     * Retrieves historical longitudinal completion, health, and view metrics.
     */
    ProfileHistoricalTrendsDto getProfileHistoricalTrends(Long targetUserId, UserPrincipal principal, int days);

    /**
     * Updates user's progress or dismissal status on an actionable recommendation.
     */
    void updateRecommendationStatus(Long targetUserId, String recommendationCode, String status, UserPrincipal principal);

    /**
     * Records an authentic, deduplicated profile view event when a non-self viewer visits a profile.
     */
    void recordProfileView(Long viewedUserId, UserPrincipal viewerPrincipal, String source);

    /**
     * Retrieves aggregate discovery analytics for recruiters within their authorized company context.
     */
    RecruiterDiscoveryAnalyticsDto getRecruiterDiscoveryAnalytics(Long companyId, UserPrincipal principal, String keyword, String location, String skill);

    /**
     * Retrieves organization-level profile health, branding checklist, and team completeness for company admins/owners.
     */
    CompanyProfileHealthDto getCompanyProfileHealth(Long companyId, UserPrincipal principal);

    /**
     * Retrieves platform-level profile completion distributions and data quality metrics for platform admins.
     */
    AdminProfileHealthAnalyticsDto getAdminProfileHealthAnalytics(UserPrincipal principal);
}

