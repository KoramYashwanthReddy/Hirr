package com.hyrrapp.modules.search.ranking.explain.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.search.ranking.explain.dto.SearchRankingExplainabilityDtos.*;
import com.hyrrapp.modules.search.ranking.explain.service.SearchRankingExplainabilityService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

/**
 * REST Controller for HUSP Module 80: Search Ranking Explainability and Decision Transparency.
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/search/ranking-explanation")
@RequiredArgsConstructor
public class SearchRankingExplainabilityController {

    private final SearchRankingExplainabilityService explainabilityService;

    @PostMapping("/explain")
    public ResponseEntity<ApiResponse<RankingExplanationResponse>> explainRanking(
            @RequestBody(required = false) RankingExplanationRequest request,
            @AuthenticationPrincipal UserPrincipal userPrincipal
    ) {
        Long userId = userPrincipal != null ? userPrincipal.getId() : null;
        RankingExplanationResponse response = explainabilityService.explainRanking(request, userId);
        return ResponseEntity.ok(ApiResponse.success("Search ranking explanation generated successfully", response));
    }

    @PostMapping("/batch")
    public ResponseEntity<ApiResponse<RankingExplanationBatchResponse>> explainBatchRanking(
            @RequestBody(required = false) RankingExplanationBatchRequest request,
            @AuthenticationPrincipal UserPrincipal userPrincipal
    ) {
        Long userId = userPrincipal != null ? userPrincipal.getId() : null;
        RankingExplanationBatchResponse response = explainabilityService.explainBatchRanking(request, userId);
        return ResponseEntity.ok(ApiResponse.success("Batch search ranking explanations generated successfully", response));
    }

    @GetMapping("/config")
    public ResponseEntity<ApiResponse<RankingExplainabilityConfigDto>> getExplainabilityConfig() {
        RankingExplainabilityConfigDto config = explainabilityService.getExplainabilityConfig();
        return ResponseEntity.ok(ApiResponse.success("Ranking explainability configuration retrieved successfully", config));
    }
}

