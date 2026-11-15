package com.hyrrapp.modules.support.trustsafety.recruitment.controller;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.trustsafety.recruitment.dto.GenerateRiskIndicatorRequest;
import com.hyrrapp.modules.support.trustsafety.recruitment.dto.ReviewRiskIndicatorRequest;
import com.hyrrapp.modules.support.trustsafety.recruitment.dto.RiskIndicatorResponse;
import com.hyrrapp.modules.support.trustsafety.recruitment.service.RiskIndicatorService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/support/trust-safety/recruitment/indicators")
@RequiredArgsConstructor
public class RiskIndicatorController {

    private final RiskIndicatorService riskIndicatorService;

    @PostMapping("/investigations/{id}")
    @PreAuthorize("@supportSecurityEvaluator.canManageAllegations()")
    public ResponseEntity<RiskIndicatorResponse> generateRiskIndicator(
            @PathVariable Long id,
            @Valid @RequestBody GenerateRiskIndicatorRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(riskIndicatorService.generateRiskIndicator(id, request, principal));
    }

    @GetMapping("/investigations/{id}")
    @PreAuthorize("@supportSecurityEvaluator.canViewRecruitmentDashboard()")
    public ResponseEntity<List<RiskIndicatorResponse>> getIndicatorsByInvestigationId(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(riskIndicatorService.getIndicatorsByInvestigationId(id, principal));
    }

    @PostMapping("/investigations/{id}/review/{indicatorId}")
    @PreAuthorize("@supportSecurityEvaluator.canReviewRiskIndicators()")
    public ResponseEntity<RiskIndicatorResponse> reviewRiskIndicator(
            @PathVariable Long id,
            @PathVariable Long indicatorId,
            @Valid @RequestBody ReviewRiskIndicatorRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(riskIndicatorService.reviewRiskIndicator(id, indicatorId, request, principal));
    }
}

