package com.hyrrapp.modules.search.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.search.zeroresult.SearchZeroResultDtos.*;
import com.hyrrapp.modules.search.zeroresult.SearchZeroResultRecoveryService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

/**
 * REST Controller for HUSP Module 78 — Zero-Result Recovery and Alternative Query Recommendations.
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/search/zero-result-recovery")
@RequiredArgsConstructor
public class SearchZeroResultRecoveryController {

    private final SearchZeroResultRecoveryService recoveryService;

    @PostMapping("/analyze")
    public ResponseEntity<ApiResponse<RecoveryAnalysisResponse>> analyzeUnsuccessfulSearch(
            @RequestBody RecoveryAnalysisRequest request,
            @AuthenticationPrincipal UserPrincipal userPrincipal
    ) {
        log.debug("Analyzing unsuccessful search for query='{}', domain='{}', resultsCount={}, user={}",
                request != null ? request.getQuery() : "",
                request != null ? request.getDomain() : "",
                request != null ? request.getTotalResults() : 0,
                userPrincipal != null ? userPrincipal.getId() : "anonymous");
        RecoveryAnalysisResponse response = recoveryService.analyzeUnsuccessfulSearch(request, userPrincipal);
        return ResponseEntity.ok(ApiResponse.success("Search recovery analysis completed successfully", response));
    }

    @PostMapping("/preview")
    public ResponseEntity<ApiResponse<RecoveryPreviewResponse>> previewAlternativeQuery(
            @RequestBody RecoveryPreviewRequest request,
            @AuthenticationPrincipal UserPrincipal userPrincipal
    ) {
        log.debug("Generating alternative query preview for origQuery='{}', propQuery='{}'",
                request != null ? request.getOriginalQuery() : "",
                request != null ? request.getProposedQuery() : "");
        RecoveryPreviewResponse response = recoveryService.previewAlternativeQuery(request, userPrincipal);
        return ResponseEntity.ok(ApiResponse.success("Alternative query preview generated successfully", response));
    }

    @PostMapping("/record-action")
    public ResponseEntity<ApiResponse<Void>> recordRecoveryAction(
            @RequestBody RecordRecoveryActionRequest request,
            @AuthenticationPrincipal UserPrincipal userPrincipal
    ) {
        log.debug("Recording search recovery application for recommendation='{}', user={}",
                request != null ? request.getSelectedRecommendationId() : "",
                userPrincipal != null ? userPrincipal.getId() : "anonymous");
        recoveryService.recordRecoveryAction(request, userPrincipal);
        return ResponseEntity.ok(ApiResponse.success("Search recovery action recorded successfully", null));
    }

    @GetMapping("/config")
    public ResponseEntity<ApiResponse<ZeroResultRecoveryConfig>> getConfiguration(
            @AuthenticationPrincipal UserPrincipal userPrincipal
    ) {
        ZeroResultRecoveryConfig config = recoveryService.getConfiguration(userPrincipal);
        return ResponseEntity.ok(ApiResponse.success("Search recovery configuration retrieved successfully", config));
    }
}

