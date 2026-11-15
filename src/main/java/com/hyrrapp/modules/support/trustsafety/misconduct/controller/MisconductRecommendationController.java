package com.hyrrapp.modules.support.trustsafety.misconduct.controller;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.trustsafety.misconduct.dto.CreateMisconductRecommendationRequest;
import com.hyrrapp.modules.support.trustsafety.misconduct.dto.ExecuteMisconductRecommendationRequest;
import com.hyrrapp.modules.support.trustsafety.misconduct.dto.MisconductRecommendationResponse;
import com.hyrrapp.modules.support.trustsafety.misconduct.dto.ReviewMisconductRecommendationRequest;
import com.hyrrapp.modules.support.trustsafety.misconduct.service.MisconductRecommendationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/support/trust-safety/report-recommendations")
@RequiredArgsConstructor
public class MisconductRecommendationController {

    private final MisconductRecommendationService recommendationService;

    @PostMapping("/reports/{reportId}")
    @PreAuthorize("@supportSecurityEvaluator.canCreateMisconductRecommendation()")
    public ResponseEntity<MisconductRecommendationResponse> createRecommendation(
            @PathVariable Long reportId,
            @Valid @RequestBody CreateMisconductRecommendationRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(recommendationService.createRecommendation(reportId, request, principal));
    }

    @GetMapping("/reports/{reportId}")
    @PreAuthorize("@supportSecurityEvaluator.canViewTrustSafetyDashboard()")
    public ResponseEntity<List<MisconductRecommendationResponse>> getRecommendationsByReportId(
            @PathVariable Long reportId) {
        return ResponseEntity.ok(recommendationService.getRecommendationsByReportId(reportId));
    }

    @PostMapping("/{recommendationId}/review")
    public ResponseEntity<MisconductRecommendationResponse> reviewRecommendation(
            @PathVariable Long recommendationId,
            @Valid @RequestBody ReviewMisconductRecommendationRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(recommendationService.reviewRecommendation(recommendationId, request, principal));
    }

    @PostMapping("/{recommendationId}/execute")
    @PreAuthorize("@supportSecurityEvaluator.canExecuteMisconductProtectiveAction()")
    public ResponseEntity<MisconductRecommendationResponse> executeRecommendation(
            @PathVariable Long recommendationId,
            @Valid @RequestBody ExecuteMisconductRecommendationRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(recommendationService.executeRecommendation(recommendationId, request, principal));
    }
}

