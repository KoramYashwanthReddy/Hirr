package com.hyrrapp.modules.recommendation.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.recommendation.dto.response.RecommendationHistoryDto;
import com.hyrrapp.modules.recommendation.enums.RecommendationCategory;
import com.hyrrapp.modules.recommendation.service.RecommendationDataRetentionService;
import com.hyrrapp.modules.recommendation.service.RecommendationHistoryService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * REST API endpoints for user recommendation history and administrative data retention.
 */
@RestController
@RequestMapping("/api/v1/recommendations/history")
@RequiredArgsConstructor
@Slf4j
public class RecommendationHistoryController {

    private final RecommendationHistoryService historyService;
    private final RecommendationDataRetentionService retentionService;

    @GetMapping
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<Page<RecommendationHistoryDto>>> getUserHistory(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(required = false) RecommendationCategory category,
            @PageableDefault(size = 20) Pageable pageable
    ) {
        Page<RecommendationHistoryDto> history = historyService.getUserHistory(principal, category, pageable);
        return ResponseEntity.ok(ApiResponse.success(history));
    }

    @PostMapping("/cleanup")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<Map<String, Object>>> triggerRetentionCleanup() {
        int purged = retentionService.executeRetentionCleanup();
        return ResponseEntity.ok(ApiResponse.success("Recommendation data retention cleanup completed",
                Map.of("purgedRecords", purged)));
    }
}
