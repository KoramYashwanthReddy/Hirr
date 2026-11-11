package com.hyrrapp.modules.referral.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.referral.dto.*;
import com.hyrrapp.modules.referral.model.ReferralFindingSeverity;
import com.hyrrapp.modules.referral.model.ReferralFindingStatus;
import com.hyrrapp.modules.referral.service.ReferralReadinessService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Administrative REST Controller exposing Referral Architecture readiness,
 * verified existing integration points, 89-module dependency roadmap, audit findings,
 * and diagnostic operational health.
 */
@Slf4j
@RestController
@RequestMapping({"/api/v1/admin/referral", "/api/admin/referral"})
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
public class ReferralAdminController {

    private final ReferralReadinessService readinessService;

    @GetMapping("/readiness")
    public ResponseEntity<ApiResponse<ReferralReadinessSummaryDto>> getReadinessSummary() {
        log.debug("Fetching Referral Architecture readiness summary");
        ReferralReadinessSummaryDto summary = readinessService.getReadinessSummary();
        return ResponseEntity.ok(ApiResponse.success("Referral architecture readiness summary retrieved successfully", summary));
    }

    @GetMapping("/components")
    public ResponseEntity<ApiResponse<List<ReferralIntegrationComponentDto>>> getComponentInventory() {
        log.debug("Fetching Referral integration component inventory");
        List<ReferralIntegrationComponentDto> components = readinessService.getComponentInventory();
        return ResponseEntity.ok(ApiResponse.success("Component inventory retrieved successfully", components));
    }

    @GetMapping("/components/{id}")
    public ResponseEntity<ApiResponse<ReferralIntegrationComponentDto>> getComponentById(@PathVariable String id) {
        log.debug("Fetching Referral integration component by id: {}", id);
        ReferralIntegrationComponentDto component = readinessService.getComponentById(id);
        if (component == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiResponse.error("Component not found with id: " + id));
        }
        return ResponseEntity.ok(ApiResponse.success("Component retrieved successfully", component));
    }

    @GetMapping("/modules")
    public ResponseEntity<ApiResponse<List<ReferralModuleRoadmapDto>>> getModuleRoadmap() {
        log.debug("Fetching Referral 89-module dependency roadmap");
        List<ReferralModuleRoadmapDto> modules = readinessService.getModuleRoadmap();
        return ResponseEntity.ok(ApiResponse.success("Module dependency roadmap retrieved successfully", modules));
    }

    @GetMapping("/risks")
    public ResponseEntity<ApiResponse<List<ReferralIntegrationRiskDto>>> getIntegrationRisks() {
        log.debug("Fetching Referral integration risks and mitigations");
        List<ReferralIntegrationRiskDto> risks = readinessService.getIntegrationRisks();
        return ResponseEntity.ok(ApiResponse.success("Integration risks retrieved successfully", risks));
    }

    @GetMapping("/diagnostics")
    public ResponseEntity<ApiResponse<ReferralArchitectureDiagnosticDto>> getDiagnostics() {
        log.debug("Fetching Referral system architecture diagnostics");
        ReferralArchitectureDiagnosticDto diagnostics = readinessService.getDiagnostics();
        return ResponseEntity.ok(ApiResponse.success("Architecture diagnostics retrieved successfully", diagnostics));
    }

    @PostMapping("/verify")
    public ResponseEntity<ApiResponse<ReferralReadinessVerificationResultDto>> verifyArchitectureReadiness() {
        log.info("Triggered on-demand architecture readiness verification sweep for Referral Platform");
        ReferralReadinessVerificationResultDto result = readinessService.verifyArchitectureReadiness();
        return ResponseEntity.ok(ApiResponse.success("Architecture readiness verification completed", result));
    }

    @GetMapping("/findings")
    public ResponseEntity<ApiResponse<List<ReferralAuditFindingDto>>> getFindings(
            @RequestParam(required = false) ReferralFindingStatus status,
            @RequestParam(required = false) ReferralFindingSeverity severity) {
        log.debug("Fetching audit findings with status={}, severity={}", status, severity);
        List<ReferralAuditFindingDto> findings = readinessService.getFindings(status, severity);
        return ResponseEntity.ok(ApiResponse.success("Audit findings retrieved successfully", findings));
    }

    @GetMapping("/findings/{id}")
    public ResponseEntity<ApiResponse<ReferralAuditFindingDto>> getFindingById(@PathVariable Long id) {
        log.debug("Fetching audit finding by id: {}", id);
        ReferralAuditFindingDto finding = readinessService.getFindingById(id);
        if (finding == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiResponse.error("Finding not found with id: " + id));
        }
        return ResponseEntity.ok(ApiResponse.success("Finding details retrieved successfully", finding));
    }

    @PostMapping("/findings")
    public ResponseEntity<ApiResponse<ReferralAuditFindingDto>> createFinding(
            @Valid @RequestBody CreateReferralFindingRequest request,
            Authentication authentication) {
        String username = authentication != null ? authentication.getName() : "ADMIN";
        log.info("Creating new referral audit finding: {} by user: {}", request.getFindingCode(), username);
        try {
            ReferralAuditFindingDto created = readinessService.createFinding(request, username);
            return ResponseEntity.status(HttpStatus.CREATED)
                    .body(ApiResponse.success("Audit finding created successfully", created));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(ApiResponse.error(e.getMessage()));
        }
    }

    @PutMapping("/findings/{id}")
    public ResponseEntity<ApiResponse<ReferralAuditFindingDto>> updateFinding(
            @PathVariable Long id,
            @Valid @RequestBody UpdateReferralFindingRequest request,
            Authentication authentication) {
        String username = authentication != null ? authentication.getName() : "ADMIN";
        log.info("Updating referral audit finding id: {} by user: {}", id, username);
        ReferralAuditFindingDto updated = readinessService.updateFinding(id, request, username);
        return ResponseEntity.ok(ApiResponse.success("Audit finding updated successfully", updated));
    }

    @PostMapping("/findings/{id}/remediate")
    public ResponseEntity<ApiResponse<ReferralAuditFindingDto>> remediateFinding(
            @PathVariable Long id,
            @Valid @RequestBody RemediateFindingRequest request,
            Authentication authentication) {
        String username = authentication != null ? authentication.getName() : "ADMIN";
        log.info("Recording remediation for finding id: {} by user: {}", id, username);
        ReferralAuditFindingDto remediated = readinessService.remediateFinding(id, request, username);
        return ResponseEntity.ok(ApiResponse.success("Remediation recorded successfully", remediated));
    }

    @PostMapping("/findings/{id}/verify")
    public ResponseEntity<ApiResponse<ReferralAuditFindingDto>> verifyFinding(
            @PathVariable Long id,
            @Valid @RequestBody VerifyFindingRequest request,
            Authentication authentication) {
        String username = authentication != null ? authentication.getName() : "ADMIN";
        log.info("Verifying audit finding id: {} by user: {}", id, username);
        ReferralAuditFindingDto verified = readinessService.verifyFinding(id, request, username);
        return ResponseEntity.ok(ApiResponse.success("Finding verified successfully", verified));
    }
}

