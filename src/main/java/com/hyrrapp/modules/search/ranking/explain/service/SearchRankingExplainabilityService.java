package com.hyrrapp.modules.search.ranking.explain.service;

import com.hyrrapp.modules.search.ranking.explain.dto.SearchRankingExplainabilityDtos.*;

/**
 * Service interface for HUSP Module 80: Search Ranking Explainability.
 */
public interface SearchRankingExplainabilityService {

    RankingExplanationResponse explainRanking(RankingExplanationRequest request, Long userId);

    RankingExplanationBatchResponse explainBatchRanking(RankingExplanationBatchRequest request, Long userId);

    RankingExplainabilityConfigDto getExplainabilityConfig();
}

