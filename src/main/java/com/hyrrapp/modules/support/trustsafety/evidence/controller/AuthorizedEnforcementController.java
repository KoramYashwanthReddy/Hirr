package com.hyrrapp.modules.support.trustsafety.evidence.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.trustsafety.evidence.dto.CreateEnforcementRecommendationRequest;
import com.hyrrapp.modules.support.trustsafety.evidence.dto.EnforcementActionResponse;
import com.hyrrapp.modules.support.trustsafety.evidence.dto.ExecuteEnforcementActionRequest;
import com.hyrrapp.modules.support.trustsafety.evidence.dto.ReviewEnforcementRecommendationRequest;
import com.hyrrapp.modules.support.trustsafety.evidence.service.AuthorizedEnforcementService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/support/trust-safety/enforcement")
@RequiredArgsConstructor
public class AuthorizedEnforcementController {

    private final AuthorizedEnforcementService enforcementService;

    @PostMapping("/investigations/{investigationId}/recommendations")
    @PreAuthorize("@supportSecurityEvaluator.canCreateEnforcementRecommendation()")
    public ResponseEntity<ApiResponse<EnforcementActionResponse>> createRecommendation(
            @PathVariable Long investigationId,
            @Valid @RequestBody CreateEnforcementRecommendationRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        EnforcementActionResponse response = enforcementService.createRecommendation(investigationId, request, principal);
        return ResponseEntity.ok(ApiResponse.success("Enforcement recommendation submitted", response));
    }

    @GetMapping("/investigations/{investigationId}/recommendations")
    public ResponseEntity<ApiResponse<List<EnforcementActionResponse>>> getRecommendationsByInvestigation(
            @PathVariable Long investigationId,
            @AuthenticationPrincipal UserPrincipal principal) {
        List<EnforcementActionResponse> list = enforcementService.getRecommendationsByInvestigationId(investigationId, principal);
        return ResponseEntity.ok(ApiResponse.success(list));
    }

    @GetMapping("/recommendations")
    public ResponseEntity<ApiResponse<List<EnforcementActionResponse>>> getRecommendationsByStatus(
            @RequestParam(required = false, defaultValue = "ALL") String status,
            @AuthenticationPrincipal UserPrincipal principal) {
        List<EnforcementActionResponse> list = enforcementService.getRecommendationsByStatus(status, principal);
        return ResponseEntity.ok(ApiResponse.success(list));
    }

    @GetMapping("/recommendations/{actionId}")
    public ResponseEntity<ApiResponse<EnforcementActionResponse>> getRecommendationById(
            @PathVariable Long actionId,
            @AuthenticationPrincipal UserPrincipal principal) {
        EnforcementActionResponse response = enforcementService.getRecommendationById(actionId, principal);
        return ResponseEntity.ok(ApiResponse.success(response));
    }

    @PostMapping("/recommendations/{actionId}/review")
    public ResponseEntity<ApiResponse<EnforcementActionResponse>> reviewRecommendation(
            @PathVariable Long actionId,
            @Valid @RequestBody ReviewEnforcementRecommendationRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        EnforcementActionResponse response = enforcementService.reviewRecommendation(actionId, request, principal);
        return ResponseEntity.ok(ApiResponse.success("Enforcement recommendation reviewed", response));
    }

    @PostMapping("/recommendations/{actionId}/execute")
    @PreAuthorize("@supportSecurityEvaluator.canExecuteEnforcementAction()")
    public ResponseEntity<ApiResponse<EnforcementActionResponse>> executeAction(
            @PathVariable Long actionId,
            @RequestBody(required = false) ExecuteEnforcementActionRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        EnforcementActionResponse response = enforcementService.executeAction(actionId, request, principal);
        return ResponseEntity.ok(ApiResponse.success("Enforcement action executed", response));
    }
}

