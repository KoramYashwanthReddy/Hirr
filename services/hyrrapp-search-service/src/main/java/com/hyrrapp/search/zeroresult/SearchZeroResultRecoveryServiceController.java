package com.hyrrapp.search.zeroresult;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.search.security.SearchPrincipal;
import com.hyrrapp.search.zeroresult.SearchZeroResultDtos.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

/**
 * REST Controller for HUSP Module 78 in Search Microservice.
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/search/zero-result-recovery")
@RequiredArgsConstructor
public class SearchZeroResultRecoveryServiceController {

    private final SearchZeroResultRecoveryService recoveryService;

    @PostMapping("/analyze")
    public ResponseEntity<ApiResponse<RecoveryAnalysisResponse>> analyzeUnsuccessfulSearch(
            @RequestBody RecoveryAnalysisRequest request,
            @AuthenticationPrincipal SearchPrincipal principal
    ) {
        log.debug("Analyzing unsuccessful search in Search Service for query='{}', resultsCount={}",
                request != null ? request.getQuery() : "",
                request != null ? request.getTotalResults() : 0);
        RecoveryAnalysisResponse response = recoveryService.analyzeUnsuccessfulSearch(request, principal);
        return ResponseEntity.ok(ApiResponse.success("Search recovery analysis completed successfully", response));
    }

    @PostMapping("/preview")
    public ResponseEntity<ApiResponse<RecoveryPreviewResponse>> previewAlternativeQuery(
            @RequestBody RecoveryPreviewRequest request,
            @AuthenticationPrincipal SearchPrincipal principal
    ) {
        RecoveryPreviewResponse response = recoveryService.previewAlternativeQuery(request, principal);
        return ResponseEntity.ok(ApiResponse.success("Alternative query preview generated successfully", response));
    }

    @PostMapping("/record-action")
    public ResponseEntity<ApiResponse<Void>> recordRecoveryAction(
            @RequestBody RecordRecoveryActionRequest request,
            @AuthenticationPrincipal SearchPrincipal principal
    ) {
        recoveryService.recordRecoveryAction(request, principal);
        return ResponseEntity.ok(ApiResponse.success("Search recovery action recorded successfully", null));
    }

    @GetMapping("/config")
    public ResponseEntity<ApiResponse<ZeroResultRecoveryConfig>> getConfiguration(
            @AuthenticationPrincipal SearchPrincipal principal
    ) {
        ZeroResultRecoveryConfig config = recoveryService.getConfiguration(principal);
        return ResponseEntity.ok(ApiResponse.success("Search recovery configuration retrieved successfully", config));
    }
}

