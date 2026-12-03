package com.hyrrapp.modules.referral.superadmin.audit.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.referral.dto.ReferralAuditEventDto;
import com.hyrrapp.modules.referral.model.ReferralAuditEventCategory;
import com.hyrrapp.modules.referral.model.ReferralAuditEventType;
import com.hyrrapp.modules.referral.model.ReferralAuditOutcome;
import com.hyrrapp.modules.referral.superadmin.audit.dto.*;
import com.hyrrapp.modules.referral.superadmin.audit.enums.ReportExportFormat;
import com.hyrrapp.modules.referral.superadmin.audit.service.ReferralAuditExplorerService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;

/**
 * Super Admin Referral Audit Explorer & Compliance Reporting Controller (Module 88).
 * Provides platform-wide immutable audit trail exploration, lifecycle timelines,
 * privileged action accountability, and cryptographic compliance exports.
 */
@Slf4j
@RestController
@RequestMapping({"/api/v1/superadmin/referrals/audit", "/api/superadmin/referrals/audit"})
@RequiredArgsConstructor
@PreAuthorize("hasRole('SUPER_ADMIN') or hasRole('SYSTEM_ADMIN') or hasRole('ADMIN') or hasAuthority('REFERRAL_AUDIT_EXPLORER') or hasAuthority('REFERRAL_SYSTEM_READ')")
public class SuperAdminReferralAuditExplorerController {

    private final ReferralAuditExplorerService auditExplorerService;

    @GetMapping("/overview")
    public ResponseEntity<ApiResponse<AuditExplorerOverviewDto>> getAuditOverview(
            @RequestParam(required = false) Long companyId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime toDate,
            Authentication authentication
    ) {
        log.debug("SuperAdmin get audit overview companyId={}, from={}, to={}", companyId, fromDate, toDate);
        AuditExplorerOverviewDto overview = auditExplorerService.getOverview(authentication, companyId, fromDate, toDate);
        return ResponseEntity.ok(ApiResponse.success("Audit explorer overview retrieved successfully", overview));
    }

    @GetMapping("/events")
    public ResponseEntity<ApiResponse<Page<ReferralAuditEventDto>>> searchAuditEvents(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime toDate,
            @RequestParam(required = false) ReferralAuditEventCategory category,
            @RequestParam(required = false) ReferralAuditEventType eventType,
            @RequestParam(required = false) Long actorUserId,
            @RequestParam(required = false) String actorQuery,
            @RequestParam(required = false) Long companyId,
            @RequestParam(required = false) Long referralId,
            @RequestParam(required = false) Long rewardId,
            @RequestParam(required = false) String ledgerTransactionReference,
            @RequestParam(required = false) Long disputeId,
            @RequestParam(required = false) String correlationId,
            @RequestParam(required = false) ReferralAuditOutcome outcome,
            @RequestParam(required = false) Boolean privilegedActionOnly,
            @PageableDefault(size = 20, sort = "occurredAt", direction = Sort.Direction.DESC) Pageable pageable,
            Authentication authentication
    ) {
        AuditSearchRequestDto request = AuditSearchRequestDto.builder()
                .fromDate(fromDate)
                .toDate(toDate)
                .category(category)
                .eventType(eventType)
                .actorUserId(actorUserId)
                .actorQuery(actorQuery)
                .companyId(companyId)
                .referralId(referralId)
                .rewardId(rewardId)
                .ledgerTransactionReference(ledgerTransactionReference)
                .disputeId(disputeId)
                .correlationId(correlationId)
                .outcome(outcome)
                .privilegedActionOnly(privilegedActionOnly)
                .build();

        log.debug("SuperAdmin search audit events: {}", request);
        Page<ReferralAuditEventDto> page = auditExplorerService.searchEvents(authentication, request, pageable);
        return ResponseEntity.ok(ApiResponse.success("Audit events retrieved successfully", page));
    }

    @GetMapping("/events/{eventUuid}")
    public ResponseEntity<ApiResponse<ReferralAuditEventDto>> getEventDetail(
            @PathVariable String eventUuid,
            Authentication authentication
    ) {
        log.debug("SuperAdmin get audit event detail: {}", eventUuid);
        ReferralAuditEventDto detail = auditExplorerService.getEventDetail(authentication, eventUuid);
        return ResponseEntity.ok(ApiResponse.success("Audit event details retrieved successfully", detail));
    }

    @GetMapping("/timeline/{targetType}/{targetReference}")
    public ResponseEntity<ApiResponse<AuditLifecycleTimelineDto>> getLifecycleTimeline(
            @PathVariable String targetType,
            @PathVariable String targetReference,
            Authentication authentication
    ) {
        log.debug("SuperAdmin get lifecycle timeline targetType={}, ref={}", targetType, targetReference);
        AuditLifecycleTimelineDto timeline = auditExplorerService.getLifecycleTimeline(authentication, targetType, targetReference);
        return ResponseEntity.ok(ApiResponse.success("Lifecycle audit timeline retrieved successfully", timeline));
    }

    @GetMapping("/privileged-access")
    public ResponseEntity<ApiResponse<Page<PrivilegedAccessEventDto>>> getPrivilegedAccessHistory(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime toDate,
            @RequestParam(required = false) Long actorUserId,
            @RequestParam(required = false) String actorQuery,
            @RequestParam(required = false) Long companyId,
            @RequestParam(required = false) ReferralAuditOutcome outcome,
            @PageableDefault(size = 20, sort = "occurredAt", direction = Sort.Direction.DESC) Pageable pageable,
            Authentication authentication
    ) {
        AuditSearchRequestDto request = AuditSearchRequestDto.builder()
                .fromDate(fromDate)
                .toDate(toDate)
                .actorUserId(actorUserId)
                .actorQuery(actorQuery)
                .companyId(companyId)
                .outcome(outcome)
                .build();

        log.debug("SuperAdmin get privileged access history: {}", request);
        Page<PrivilegedAccessEventDto> page = auditExplorerService.getPrivilegedAccessHistory(authentication, request, pageable);
        return ResponseEntity.ok(ApiResponse.success("Privileged access history retrieved successfully", page));
    }

    @PostMapping("/reports/generate")
    public ResponseEntity<ApiResponse<ComplianceReportSummaryDto>> generateComplianceReport(
            @Valid @RequestBody ComplianceReportRequestDto request,
            Authentication authentication
    ) {
        log.info("SuperAdmin generate compliance report type={}, format={}", request.getReportType(), request.getExportFormat());
        ComplianceReportSummaryDto summary = auditExplorerService.generateComplianceReport(authentication, request);
        return ResponseEntity.ok(ApiResponse.success("Compliance audit report generated successfully", summary));
    }

    @GetMapping("/reports/{reportReference}/download")
    public ResponseEntity<byte[]> downloadComplianceReport(
            @PathVariable String reportReference,
            Authentication authentication
    ) {
        log.info("SuperAdmin download compliance report ref={}", reportReference);
        byte[] data = auditExplorerService.exportReportData(authentication, reportReference);

        boolean isJson = reportReference.toLowerCase().contains("json");
        MediaType mediaType = isJson ? MediaType.APPLICATION_JSON : MediaType.parseMediaType("text/csv");
        String extension = isJson ? ".json" : ".csv";

        return ResponseEntity.ok()
                .contentType(mediaType)
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + reportReference + extension + "\"")
                .body(data);
    }

    @GetMapping("/reports/history")
    public ResponseEntity<ApiResponse<Page<ComplianceReportSummaryDto>>> getReportHistory(
            @RequestParam(required = false) Long companyId,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable,
            Authentication authentication
    ) {
        log.debug("SuperAdmin get compliance report history companyId={}", companyId);
        Page<ComplianceReportSummaryDto> page = auditExplorerService.getReportHistory(authentication, companyId, pageable);
        return ResponseEntity.ok(ApiResponse.success("Compliance reports history retrieved successfully", page));
    }
}

