package com.hyrrapp.common.supplychain.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.supplychain.dto.*;
import com.hyrrapp.common.supplychain.service.SupplyChainSecurityService;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Slf4j
@RestController
@RequestMapping("/api/v1/support/supply-chain")
@RequiredArgsConstructor
public class SupplyChainSecurityController {

    private final SupplyChainSecurityService supplyChainService;

    @GetMapping("/catalog")
    @PreAuthorize("@supportSecurityEvaluator.canViewSupplyChainDashboard()")
    public ResponseEntity<ApiResponse<SupplyChainCatalogDto>> getCatalog() {
        SupplyChainCatalogDto catalog = supplyChainService.getCatalog();
        return ResponseEntity.ok(ApiResponse.success("Supply chain catalog retrieved successfully", catalog));
    }

    @GetMapping("/summary")
    @PreAuthorize("@supportSecurityEvaluator.canViewSupplyChainDashboard()")
    public ResponseEntity<ApiResponse<SupplyChainSummaryDto>> getSummary() {
        SupplyChainSummaryDto summary = supplyChainService.getSummary();
        return ResponseEntity.ok(ApiResponse.success("Supply chain summary metrics retrieved successfully", summary));
    }

    @GetMapping("/dependencies")
    @PreAuthorize("@supportSecurityEvaluator.canViewSupplyChainDashboard()")
    public ResponseEntity<ApiResponse<List<DependencyItemDto>>> getDependencies(
            @RequestParam(required = false) String ecosystem,
            @RequestParam(required = false) String scope) {
        List<DependencyItemDto> items = supplyChainService.getDependencies(ecosystem, scope);
        return ResponseEntity.ok(ApiResponse.success("Dependencies retrieved successfully", items));
    }

    @GetMapping("/vulnerabilities")
    @PreAuthorize("@supportSecurityEvaluator.canViewSupplyChainDashboard()")
    public ResponseEntity<ApiResponse<List<VulnerabilityFindingDto>>> getVulnerabilities(
            @RequestParam(required = false) String severity,
            @RequestParam(required = false) String status) {
        List<VulnerabilityFindingDto> vulns = supplyChainService.getVulnerabilities(severity, status);
        return ResponseEntity.ok(ApiResponse.success("Vulnerabilities retrieved successfully", vulns));
    }

    @PostMapping("/vulnerabilities/triage")
    @PreAuthorize("@supportSecurityEvaluator.canManageSupplyChainSecurity()")
    public ResponseEntity<ApiResponse<VulnerabilityFindingDto>> triageVulnerability(
            @Valid @RequestBody TriageVulnerabilityRequest request,
            @AuthenticationPrincipal UserPrincipal principal,
            HttpServletRequest servletRequest) {
        String clientIp = extractClientIp(servletRequest);
        VulnerabilityFindingDto result = supplyChainService.triageVulnerability(request, principal, clientIp);
        return ResponseEntity.ok(ApiResponse.success("Vulnerability triaged successfully", result));
    }

    @PostMapping("/exceptions")
    @PreAuthorize("@supportSecurityEvaluator.canApproveVulnerabilityException()")
    public ResponseEntity<ApiResponse<VulnerabilityFindingDto>> registerException(
            @Valid @RequestBody CreateExceptionRequest request,
            @AuthenticationPrincipal UserPrincipal principal,
            HttpServletRequest servletRequest) {
        String clientIp = extractClientIp(servletRequest);
        VulnerabilityFindingDto result = supplyChainService.registerException(request, principal, clientIp);
        return ResponseEntity.ok(ApiResponse.success("Vulnerability exception approved successfully", result));
    }

    @GetMapping("/sbom")
    @PreAuthorize("@supportSecurityEvaluator.canViewSupplyChainDashboard()")
    public ResponseEntity<ApiResponse<SbomSummaryDto>> getSbom() {
        SbomSummaryDto sbom = supplyChainService.getSbomSummary();
        return ResponseEntity.ok(ApiResponse.success("SBOM summary retrieved successfully", sbom));
    }

    @PostMapping("/scan")
    @PreAuthorize("@supportSecurityEvaluator.canManageSupplyChainSecurity()")
    public ResponseEntity<ApiResponse<AutomatedScanResultDto>> runScan(
            @AuthenticationPrincipal UserPrincipal principal,
            HttpServletRequest servletRequest) {
        String clientIp = extractClientIp(servletRequest);
        AutomatedScanResultDto result = supplyChainService.runAutomatedScan(principal, clientIp);
        return ResponseEntity.ok(ApiResponse.success(result.getMessage(), result));
    }

    @GetMapping("/audit-ledger")
    @PreAuthorize("@supportSecurityEvaluator.canViewSupplyChainDashboard()")
    public ResponseEntity<ApiResponse<List<SupplyChainAuditDto>>> getAuditLedger() {
        List<SupplyChainAuditDto> ledger = supplyChainService.getAuditLedger();
        return ResponseEntity.ok(ApiResponse.success("Supply chain audit ledger retrieved successfully", ledger));
    }

    private String extractClientIp(HttpServletRequest request) {
        if (request == null) return "127.0.0.1";
        String xForwarded = request.getHeader("X-Forwarded-For");
        if (xForwarded != null && !xForwarded.isBlank()) {
            return xForwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr() != null ? request.getRemoteAddr() : "127.0.0.1";
    }
}

