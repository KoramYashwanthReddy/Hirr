package com.hyrrapp.modules.resumeintelligence.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.resumeintelligence.dto.ArchitectureDiagnosticDto;
import com.hyrrapp.modules.resumeintelligence.dto.ComponentInventoryItemDto;
import com.hyrrapp.modules.resumeintelligence.dto.IntegrationRiskDto;
import com.hyrrapp.modules.resumeintelligence.dto.ModuleDependencyStatusDto;
import com.hyrrapp.modules.resumeintelligence.dto.ReadinessVerificationResultDto;
import com.hyrrapp.modules.resumeintelligence.dto.ResumeIntelligenceReadinessSummaryDto;
import com.hyrrapp.modules.resumeintelligence.service.ResumeIntelligenceReadinessService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Administrative REST Controller exposing Resume Intelligence architecture readiness,
 * verified existing components, 25-module dependency roadmap, and diagnostic operational health.
 */
@Slf4j
@RestController
@RequestMapping({"/api/v1/admin/resume-intelligence", "/api/admin/resume-intelligence"})
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
public class ResumeIntelligenceAdminController {

    private final ResumeIntelligenceReadinessService readinessService;

    @GetMapping("/readiness")
    public ResponseEntity<ApiResponse<ResumeIntelligenceReadinessSummaryDto>> getReadinessSummary() {
        log.debug("Fetching Resume Intelligence architecture readiness summary");
        ResumeIntelligenceReadinessSummaryDto summary = readinessService.getReadinessSummary();
        return ResponseEntity.ok(ApiResponse.success("Architecture readiness summary retrieved successfully", summary));
    }

    @GetMapping("/components")
    public ResponseEntity<ApiResponse<List<ComponentInventoryItemDto>>> getComponentInventory() {
        log.debug("Fetching Resume Intelligence component inventory");
        List<ComponentInventoryItemDto> components = readinessService.getComponentInventory();
        return ResponseEntity.ok(ApiResponse.success("Component inventory retrieved successfully", components));
    }

    @GetMapping("/modules")
    public ResponseEntity<ApiResponse<List<ModuleDependencyStatusDto>>> getModuleDependencyStatus() {
        log.debug("Fetching Resume Intelligence 25-module dependency roadmap");
        List<ModuleDependencyStatusDto> modules = readinessService.getModuleDependencyStatus();
        return ResponseEntity.ok(ApiResponse.success("Module dependency roadmap retrieved successfully", modules));
    }

    @GetMapping("/risks")
    public ResponseEntity<ApiResponse<List<IntegrationRiskDto>>> getIntegrationRisks() {
        log.debug("Fetching Resume Intelligence integration risks and gaps");
        List<IntegrationRiskDto> risks = readinessService.getIntegrationRisks();
        return ResponseEntity.ok(ApiResponse.success("Integration risks retrieved successfully", risks));
    }

    @GetMapping("/diagnostics")
    public ResponseEntity<ApiResponse<ArchitectureDiagnosticDto>> getDiagnostics() {
        log.debug("Fetching Resume Intelligence system diagnostics");
        ArchitectureDiagnosticDto diagnostics = readinessService.getDiagnostics();
        return ResponseEntity.ok(ApiResponse.success("System diagnostics retrieved successfully", diagnostics));
    }

    @PostMapping("/verify")
    public ResponseEntity<ApiResponse<ReadinessVerificationResultDto>> verifyReadiness() {
        log.info("Triggered on-demand architecture readiness verification sweep");
        ReadinessVerificationResultDto result = readinessService.verifyArchitectureReadiness();
        return ResponseEntity.ok(ApiResponse.success("Architecture readiness verification completed", result));
    }
}

