package com.hyrrapp.search.ranking.document;

import lombok.Builder;
import lombok.Value;

/**
 * Explainable, deterministic breakdown of a recruitment document's query-relevance score (Module 28).
 */
@Value
@Builder
public class DocumentScoreBreakdown {

    Long documentId;
    Double baseRetrievalScore;
    double titleMatchBoost;
    double categoryMatchBoost;
    double filenameMatchBoost;
    Double compositeScore;
    DocumentMatchQualityTier matchQualityTier;
    int matchedTitleTokenCount;
}

