package com.hyrrapp.modules.recommendation.integration.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.recommendation.integration.dto.*;

/**
 * Master service contract for Module 26: Recommendation REST APIs & Backend Integration Layer.
 * Coordinates cross-cutting recommendation consumption across Job Seekers, Recruiters,
 * Hiring Managers, Interviewers, Company Administrators, and Platform Operators.
 */
public interface RecommendationIntegrationService {

    /**
     * Aggregates, scores, ranks, and returns a unified composite recommendation feed
     * honoring the caller's role, preferences, suppressions, and active experiments.
     */
    UnifiedRecommendationFeedResponse getUnifiedFeed(UserPrincipal principal, UnifiedRecommendationFeedRequest request);

    /**
     * Retrieves a role-aware executive overview of top recommendations across all eligible categories.
     */
    UnifiedRecommendationOverviewDto getUnifiedOverview(UserPrincipal principal);

    /**
     * Retrieves requisition-scoped candidate matching and workflow recommendations for Hiring Managers.
     */
    HiringManagerRecommendationOverviewDto getHiringManagerOverview(UserPrincipal principal, Long companyId, Long jobId);

    /**
     * Retrieves assigned interview preparation recommendations, candidate dossiers, and rubrics for Interviewers.
     */
    InterviewerRecommendationOverviewDto getInterviewerOverview(UserPrincipal principal);

    /**
     * Retrieves tenant-isolated company recommendation overview and candidate intelligence for Company Owners/Admins.
     */
    UnifiedRecommendationOverviewDto getCompanyRecommendationOverview(UserPrincipal principal, Long companyId);

    /**
     * Retrieves comprehensive hiring intelligence, pipeline telemetry, bottlenecks, and prioritized
     * recommendations for Company Owners and Company Administrators (Module 35).
     */
    CompanyHiringIntelligenceDto getCompanyHiringIntelligence(UserPrincipal principal, Long companyId);

    /**
     * Retrieves the authoritative catalog of all integrated recommendation REST endpoints,
     * parameters, access policies, caching mechanisms, and tenant boundary controls.
     */
    RecommendationApiCatalogDto getApiCatalog();
}
