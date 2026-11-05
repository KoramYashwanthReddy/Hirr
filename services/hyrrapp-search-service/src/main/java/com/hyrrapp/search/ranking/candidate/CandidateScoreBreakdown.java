package com.hyrrapp.search.ranking.candidate;

import lombok.Builder;
import lombok.Value;

/**
 * Auditable, privacy-safe breakdown of a candidate's query relevance score (Module 26).
 *
 * <p>Contains only numeric signal contributions and counts — never raw candidate PII.
 */
@Value
@Builder
public class CandidateScoreBreakdown {

    Long candidateId;
    Double baseRetrievalScore;
    double skillMatchBoost;
    double headlineMatchBoost;
    double locationMatchBoost;
    Double compositeScore;
    CandidateMatchQualityTier matchQualityTier;
    int matchedSkillCount;
    int matchedHeadlineTokenCount;
}

