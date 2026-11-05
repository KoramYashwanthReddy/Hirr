package com.hyrrapp.search.ranking.company;

import lombok.Builder;
import lombok.Value;

/**
 * Explainable, deterministic breakdown of a company or organization's query-relevance score (Module 28).
 */
@Value
@Builder
public class CompanyScoreBreakdown {

    Long companyId;
    Double baseRetrievalScore;
    double nameMatchBoost;
    double industryMatchBoost;
    double locationMatchBoost;
    double descriptionMatchBoost;
    Double compositeScore;
    CompanyMatchQualityTier matchQualityTier;
    int matchedIndustryCount;
    int matchedNameTokenCount;
}

