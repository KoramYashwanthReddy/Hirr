package com.hyrrapp.modules.support.trustsafety.appeals.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.trustsafety.appeals.dto.RepeatAnalysisResponse;
import com.hyrrapp.modules.support.trustsafety.appeals.dto.ReviewRepeatAnalysisRequest;
import com.hyrrapp.modules.support.trustsafety.appeals.service.TrustSafetyRepeatAnalysisService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/support/trust-safety/repeat-analysis")
@RequiredArgsConstructor
public class TrustSafetyRepeatAnalysisController {

    private final TrustSafetyRepeatAnalysisService repeatAnalysisService;

    @GetMapping("/{targetType}/{targetId}")
    @PreAuthorize("@supportSecurityEvaluator.canViewRepeatAnalysis()")
    public ResponseEntity<ApiResponse<RepeatAnalysisResponse>> analyzeTarget(
            @PathVariable String targetType,
            @PathVariable Long targetId,
            @AuthenticationPrincipal UserPrincipal principal) {
        RepeatAnalysisResponse response = repeatAnalysisService.analyzeTarget(targetType, targetId, principal);
        return ResponseEntity.ok(ApiResponse.success(response));
    }

    @GetMapping("/unreviewed")
    @PreAuthorize("@supportSecurityEvaluator.canViewRepeatAnalysis()")
    public ResponseEntity<ApiResponse<Page<RepeatAnalysisResponse>>> getUnreviewedRepeatAnalyses(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @AuthenticationPrincipal UserPrincipal principal) {
        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "analyzedAt"));
        Page<RepeatAnalysisResponse> response = repeatAnalysisService.getUnreviewedRepeatAnalyses(pageable);
        return ResponseEntity.ok(ApiResponse.success(response));
    }

    @PostMapping("/{analysisId}/review")
    @PreAuthorize("@supportSecurityEvaluator.canReviewRepeatAnalysis()")
    public ResponseEntity<ApiResponse<RepeatAnalysisResponse>> recordHumanReview(
            @PathVariable Long analysisId,
            @Valid @RequestBody ReviewRepeatAnalysisRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        RepeatAnalysisResponse response = repeatAnalysisService.recordHumanReview(analysisId, request, principal);
        return ResponseEntity.ok(ApiResponse.success("Repeat-offender review notes recorded", response));
    }
}

