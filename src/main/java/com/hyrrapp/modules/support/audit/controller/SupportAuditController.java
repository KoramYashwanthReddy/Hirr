package com.hyrrapp.modules.support.audit.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.support.audit.dto.*;
import com.hyrrapp.modules.support.audit.entity.FindingCategory;
import com.hyrrapp.modules.support.audit.entity.FindingSeverity;
import com.hyrrapp.modules.support.audit.entity.FindingVerificationStatus;
import com.hyrrapp.modules.support.audit.service.SupportAuditService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Slf4j
@Validated
@RestController
@RequestMapping("/api/v1/support/audit")
@RequiredArgsConstructor
public class SupportAuditController {

    private final SupportAuditService auditService;

    @PostMapping("/runs")
    @PreAuthorize("hasAnyRole('SUPPORT_ADMIN', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<SupportAuditRunDto>> triggerAuditRun(
            @Valid @RequestBody(required = false) TriggerAuditRequest request,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        String actor = (userDetails != null) ? userDetails.getUsername() : "admin";
        log.info("Audit execution initiated by [{}]", actor);
        SupportAuditRunDto run = auditService.triggerAuditRun(request, actor);
        return ResponseEntity.ok(ApiResponse.success("Support audit execution completed successfully", run));
    }

    @GetMapping("/runs")
    @PreAuthorize("@supportSecurity.canReadAudits()")
    public ResponseEntity<ApiResponse<List<SupportAuditRunDto>>> listAuditRuns() {
        List<SupportAuditRunDto> runs = auditService.listAuditRuns();
        return ResponseEntity.ok(ApiResponse.success("Audit runs retrieved successfully", runs));
    }

    @GetMapping("/runs/latest")
    @PreAuthorize("@supportSecurity.canReadAudits()")
    public ResponseEntity<ApiResponse<SupportAuditRunDto>> getLatestAuditRun() {
        SupportAuditRunDto latest = auditService.getLatestAuditRun();
        return ResponseEntity.ok(ApiResponse.success("Latest audit run retrieved successfully", latest));
    }

    @GetMapping("/runs/{runId}")
    @PreAuthorize("@supportSecurity.canReadAudits()")
    public ResponseEntity<ApiResponse<SupportAuditRunDto>> getAuditRun(@PathVariable String runId) {
        SupportAuditRunDto run = auditService.getAuditRun(runId);
        return ResponseEntity.ok(ApiResponse.success("Audit run details retrieved successfully", run));
    }

    @GetMapping("/runs/{runId}/findings")
    @PreAuthorize("@supportSecurity.canReadAudits()")
    public ResponseEntity<ApiResponse<Page<SupportAuditFindingDto>>> searchFindings(
            @PathVariable String runId,
            @RequestParam(required = false) FindingSeverity severity,
            @RequestParam(required = false) FindingCategory category,
            @RequestParam(required = false) FindingVerificationStatus verificationStatus,
            @RequestParam(required = false) String component,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size
    ) {
        Pageable pageable = PageRequest.of(page, size);
        Page<SupportAuditFindingDto> findings = auditService.searchFindings(
                runId, severity, category, verificationStatus, component, pageable);
        return ResponseEntity.ok(ApiResponse.success("Audit findings retrieved successfully", findings));
    }

    @GetMapping("/summary")
    @PreAuthorize("@supportSecurity.canReadAudits()")
    public ResponseEntity<ApiResponse<SupportAuditSummaryDto>> getAuditSummary() {
        SupportAuditSummaryDto summary = auditService.getAuditSummary();
        return ResponseEntity.ok(ApiResponse.success("Support audit summary retrieved successfully", summary));
    }

    @GetMapping("/inventory")
    @PreAuthorize("@supportSecurity.canReadAudits()")
    public ResponseEntity<ApiResponse<ArchitectureInventoryDto>> getRepositoryInventory() {
        ArchitectureInventoryDto inventory = auditService.getRepositoryInventory();
        return ResponseEntity.ok(ApiResponse.success("Repository architecture inventory retrieved successfully", inventory));
    }

    @GetMapping("/architecture")
    @PreAuthorize("@supportSecurity.canReadAudits()")
    public ResponseEntity<ApiResponse<ArchitectureOverviewDto>> getArchitectureOverview() {
        ArchitectureOverviewDto architecture = auditService.getArchitectureOverview();
        return ResponseEntity.ok(ApiResponse.success("Support system architecture overview retrieved successfully", architecture));
    }
}

