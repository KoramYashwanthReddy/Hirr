package com.hyrrapp.modules.support.trustsafety.appeals.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.trustsafety.appeals.dto.AuditReportExportResponse;
import com.hyrrapp.modules.support.trustsafety.appeals.dto.CreateAuditReportExportRequest;
import com.hyrrapp.modules.support.trustsafety.appeals.dto.TrustSafetyAuditOverviewDto;
import com.hyrrapp.modules.support.trustsafety.appeals.service.TrustSafetyAuditReportingService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;

@RestController
@RequestMapping("/api/v1/support/trust-safety/audit-reports")
@RequiredArgsConstructor
public class TrustSafetyAuditReportingController {

    private final TrustSafetyAuditReportingService auditReportingService;

    @GetMapping("/overview")
    @PreAuthorize("@supportSecurityEvaluator.canViewTrustSafetyAuditReports()")
    public ResponseEntity<ApiResponse<TrustSafetyAuditOverviewDto>> getOperationalOverview(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime endDate,
            @AuthenticationPrincipal UserPrincipal principal) {
        TrustSafetyAuditOverviewDto dto = auditReportingService.getOperationalOverview(startDate, endDate, principal);
        return ResponseEntity.ok(ApiResponse.success(dto));
    }

    @PostMapping("/exports")
    @PreAuthorize("@supportSecurityEvaluator.canExportTrustSafetyAuditReports()")
    public ResponseEntity<ApiResponse<AuditReportExportResponse>> generateReportExport(
            @Valid @RequestBody CreateAuditReportExportRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        AuditReportExportResponse response = auditReportingService.generateReportExport(request, principal);
        return ResponseEntity.ok(ApiResponse.success("Audit report export generated", response));
    }

    @PostMapping("/exports/download-direct")
    @PreAuthorize("@supportSecurityEvaluator.canExportTrustSafetyAuditReports()")
    public ResponseEntity<byte[]> downloadReportDirect(
            @Valid @RequestBody CreateAuditReportExportRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        AuditReportExportResponse response = auditReportingService.generateReportExport(request, principal);
        byte[] csvBytes = response.getCsvContent() != null ? response.getCsvContent().getBytes() : new byte[0];
        String filename = "trust_safety_audit_" + response.getExportReference() + ".csv";

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
                .contentType(MediaType.parseMediaType("text/csv"))
                .body(csvBytes);
    }
}

