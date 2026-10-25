package com.hyrrapp.common.performance;

/**
 * Representative end-to-end user journeys for performance benchmarking (Module 55).
 */
public enum UserJourneyType {
    /**
     * Candidate Journey: Auth -> Profile Retrieval -> Job Search & Filter -> Job Detail -> Recommendations -> Application Submission.
     */
    CANDIDATE_JOURNEY,

    /**
     * Recruiter Journey: Auth -> Recruiter Dashboard -> Job Management -> Application Pipeline Review -> Candidate Stage Transition.
     */
    RECRUITER_JOURNEY,

    /**
     * Company Admin Journey: Auth -> Company Profile -> Team Members -> Subscription Plan & Quota Checks -> Audit Logs.
     */
    COMPANY_ADMIN_JOURNEY,

    /**
     * Search & Recommendation Journey: Multi-facet Search -> Filter Facets -> Relevance Re-ranking -> Recommendation Explanations.
     */
    SEARCH_RECOMMENDATION_JOURNEY
}
