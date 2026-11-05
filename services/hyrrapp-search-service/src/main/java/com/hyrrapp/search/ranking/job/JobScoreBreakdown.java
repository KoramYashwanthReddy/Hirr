package com.hyrrapp.search.ranking.job;

import lombok.Builder;
import lombok.Value;

/**
 * Explainable, deterministic breakdown of a job requisition's query-relevance score (Module 27).
 */
@Value
@Builder
public class JobScoreBreakdown {

    Long jobId;
    Double baseRetrievalScore;
    double titleMatchBoost;
    double skillMatchBoost;
    double contextualAlignmentBoost;
    double descriptionMatchBoost;
    Double compositeScore;
    JobMatchQualityTier matchQualityTier;
    int matchedSkillCount;
    int matchedTitleTokenCount;
}

