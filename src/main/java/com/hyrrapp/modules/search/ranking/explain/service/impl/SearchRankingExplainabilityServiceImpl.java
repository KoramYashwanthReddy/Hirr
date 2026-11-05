package com.hyrrapp.modules.search.ranking.explain.service.impl;

import com.hyrrapp.modules.search.ranking.explain.dto.SearchRankingExplainabilityDtos.*;
import com.hyrrapp.modules.search.ranking.explain.service.SearchRankingExplainabilityEngine;
import com.hyrrapp.modules.search.ranking.explain.service.SearchRankingExplainabilityService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

/**
 * Service implementation for HUSP Module 80: Search Ranking Explainability.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SearchRankingExplainabilityServiceImpl implements SearchRankingExplainabilityService {

    private final SearchRankingExplainabilityEngine explainabilityEngine;

    @Override
    public RankingExplanationResponse explainRanking(RankingExplanationRequest request, Long userId) {
        log.info("Generating search ranking explanation for entityId={} entityType={} by user={}",
                request != null ? request.getEntityId() : null,
                request != null ? request.getEntityType() : null,
                userId);

        return explainabilityEngine.generateExplanation(request);
    }

    @Override
    public RankingExplanationBatchResponse explainBatchRanking(RankingExplanationBatchRequest request, Long userId) {
        log.info("Generating batch search ranking explanations for query='{}' items={} by user={}",
                request != null ? request.getQuery() : null,
                request != null && request.getItems() != null ? request.getItems().size() : 0,
                userId);

        if (request == null || request.getItems() == null || request.getItems().isEmpty()) {
            return RankingExplanationBatchResponse.builder()
                    .query(request != null ? request.getQuery() : "")
                    .totalExplained(0)
                    .explanations(List.of())
                    .build();
        }

        List<RankingExplanationResponse> responses = new ArrayList<>();
        for (RankingExplanationRequest item : request.getItems()) {
            if (item.getQuery() == null || item.getQuery().isBlank()) {
                item.setQuery(request.getQuery());
            }
            if (item.getSearchExecutionId() == null) {
                item.setSearchExecutionId(request.getSearchExecutionId());
            }
            responses.add(explainabilityEngine.generateExplanation(item));
        }

        return RankingExplanationBatchResponse.builder()
                .query(request.getQuery())
                .totalExplained(responses.size())
                .explanations(responses)
                .build();
    }

    @Override
    public RankingExplainabilityConfigDto getExplainabilityConfig() {
        return explainabilityEngine.getExplainabilityConfig();
    }
}

