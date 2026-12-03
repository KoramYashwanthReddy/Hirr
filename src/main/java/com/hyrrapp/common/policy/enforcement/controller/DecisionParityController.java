package com.hyrrapp.common.policy.enforcement.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.policy.enforcement.dto.EnforcementDtos.*;
import com.hyrrapp.common.policy.enforcement.parity.DecisionParityService;
import com.hyrrapp.common.policy.enforcement.parity.DecisionParityService.ParityCoverageReport;
import com.hyrrapp.common.policy.simulation.PolicySimulationModels;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Administrative APIs for Shadow Evaluation & Decision-Parity Verification (Part X Sections 353-354).
 */
@RestController
@RequestMapping("/api/v1/iam/decision-parity")
@RequiredArgsConstructor
public class DecisionParityController {

    private final DecisionParityService parityService;
    private final EnforcementDtoMapper mapper;

    @GetMapping("/overview")
    @PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN','SYSTEM_ADMIN','SECURITY_ADMIN','AUDIT_ADMIN','COMPLIANCE_ADMIN','COMPANY_OWNER','COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<ParitySummaryDto>> overview(
            @RequestParam(required = false) String domainId,
            @RequestParam(required = false) Long tenantId,
            @AuthenticationPrincipal UserPrincipal principal) {
        mapper.authorizeDiagnosticScope(tenantId, principal);
        ParityCoverageReport coverage = parityService.computeCoverage(domainId);
        List<DecisionComparisonDto> comparisons = parityService.recentComparisons(domainId).stream()
                .filter(c -> tenantId == null || tenantId.equals(c.getCompanyId()))
                .map(mapper::toDto).toList();
        return ResponseEntity.ok(ApiResponse.success("Decision parity overview retrieved",
                new ParitySummaryDto(coverage, comparisons)));
    }

    @GetMapping("/shadow-evaluations")
    @PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN','SYSTEM_ADMIN','SECURITY_ADMIN','AUDIT_ADMIN','COMPLIANCE_ADMIN','COMPANY_OWNER','COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<List<ShadowEvaluationDto>>> shadowEvaluations(
            @RequestParam(required = false) String domainId,
            @RequestParam(required = false) Long tenantId,
            @AuthenticationPrincipal UserPrincipal principal) {
        mapper.authorizeDiagnosticScope(tenantId, principal);
        List<ShadowEvaluationDto> list = parityService.recentShadowEvaluations(domainId).stream()
                .filter(s -> tenantId == null || tenantId.equals(s.getCompanyId()))
                .map(mapper::toDto).toList();
        return ResponseEntity.ok(ApiResponse.success("Shadow evaluations retrieved", list));
    }

    @GetMapping("/comparisons")
    @PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN','SYSTEM_ADMIN','SECURITY_ADMIN','AUDIT_ADMIN','COMPLIANCE_ADMIN','COMPANY_OWNER','COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<List<DecisionComparisonDto>>> comparisons(
            @RequestParam(required = false) String domainId,
            @RequestParam(required = false) Long tenantId,
            @AuthenticationPrincipal UserPrincipal principal) {
        mapper.authorizeDiagnosticScope(tenantId, principal);
        List<DecisionComparisonDto> list = parityService.recentComparisons(domainId).stream()
                .filter(c -> tenantId == null || tenantId.equals(c.getCompanyId()))
                .map(mapper::toDto).toList();
        return ResponseEntity.ok(ApiResponse.success("Decision comparisons retrieved", list));
    }

    @PostMapping("/comparisons/{comparisonId}/reproduce")
    @PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN','SYSTEM_ADMIN','SECURITY_ADMIN')")
    public ResponseEntity<ApiResponse<PolicySimulationModels.Result>> reproduce(
            @PathVariable String comparisonId,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(ApiResponse.success("Non-authoritative simulation reproduction completed",
                parityService.reproduceComparisonViaSimulation(comparisonId, String.valueOf(principal.getId()))));
    }
}
