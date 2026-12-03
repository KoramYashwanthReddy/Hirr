package com.hyrrapp.modules.referral.superadmin.audit.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.referral.dto.ReferralAuditEventDto;
import com.hyrrapp.modules.referral.model.ReferralAuditEventCategory;
import com.hyrrapp.modules.referral.model.ReferralAuditEventType;
import com.hyrrapp.modules.referral.model.ReferralAuditOutcome;
import com.hyrrapp.modules.referral.superadmin.audit.dto.AuditLifecycleTimelineDto;
import com.hyrrapp.modules.referral.superadmin.audit.dto.AuditSearchRequestDto;
import com.hyrrapp.modules.referral.superadmin.audit.dto.ComplianceReportRequestDto;
import com.hyrrapp.modules.referral.superadmin.audit.dto.ComplianceReportSummaryDto;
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
 * Company-scoped Referral Audit Controller (Module 88).
 * Strictly enforces tenant boundaries: company owners, admins, and recruiters
 * can only explore audit events and request reports within their authorized company tenant.
 */
@Slf4j
@RestController
@RequestMapping({"/api/v1/company/{companyId}/referrals/audit", "/api/company/{companyId}/referrals/audit"})
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER', 'ADMIN', 'SUPER_ADMIN', 'SYSTEM_ADMIN')")
public class CompanyReferralAuditController {

    private final ReferralAuditExplorerService auditExplorerService;

    @GetMapping("/events")
    public ResponseEntity<ApiResponse<Page<ReferralAuditEventDto>>> getCompanyAuditEvents(
            @PathVariable Long companyId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime toDate,
            @RequestParam(required = false) ReferralAuditEventCategory category,
            @RequestParam(required = false) ReferralAuditEventType eventType,
            @RequestParam(required = false) Long referralId,
            @RequestParam(required = false) ReferralAuditOutcome outcome,
            @PageableDefault(size = 20, sort = "occurredAt", direction = Sort.Direction.DESC) Pageable pageable,
            Authentication authentication
    ) {
        log.debug("Get company audit events companyId={}", companyId);
        AuditSearchRequestDto request = AuditSearchRequestDto.builder()
                .companyId(companyId)
                .fromDate(fromDate)
                .toDate(toDate)
                .category(category)
                .eventType(eventType)
                .referralId(referralId)
                .outcome(outcome)
                .build();

        Page<ReferralAuditEventDto> page = auditExplorerService.searchEvents(authentication, request, pageable);
        return ResponseEntity.ok(ApiResponse.success("Company referral audit events retrieved successfully", page));
    }

    @GetMapping("/events/{eventUuid}")
    public ResponseEntity<ApiResponse<ReferralAuditEventDto>> getCompanyEventDetail(
            @PathVariable Long companyId,
            @PathVariable String eventUuid,
            Authentication authentication
    ) {
        log.debug("Get company audit event detail companyId={}, eventUuid={}", companyId, eventUuid);
        ReferralAuditEventDto detail = auditExplorerService.getEventDetail(authentication, eventUuid);
        if (detail.getCompanyId() != null && !detail.getCompanyId().equals(companyId)) {
            return ResponseEntity.status(org.springframework.http.HttpStatus.FORBIDDEN)
                    .body(ApiResponse.error("Audit event does not belong to specified company"));
        }
        return ResponseEntity.ok(ApiResponse.success("Audit event detail retrieved successfully", detail));
    }

    @GetMapping("/timeline/{targetType}/{targetReference}")
    public ResponseEntity<ApiResponse<AuditLifecycleTimelineDto>> getCompanyTimeline(
            @PathVariable Long companyId,
            @PathVariable String targetType,
            @PathVariable String targetReference,
            Authentication authentication
    ) {
        log.debug("Get company audit timeline companyId={}, targetType={}, ref={}", companyId, targetType, targetReference);
        AuditLifecycleTimelineDto timeline = auditExplorerService.getLifecycleTimeline(authentication, targetType, targetReference);
        if (timeline.getCompanyId() != null && !timeline.getCompanyId().equals(companyId)) {
            return ResponseEntity.status(org.springframework.http.HttpStatus.FORBIDDEN)
                    .body(ApiResponse.error("Timeline does not belong to specified company"));
        }
        return ResponseEntity.ok(ApiResponse.success("Company audit timeline retrieved successfully", timeline));
    }

    @PostMapping("/reports/generate")
    public ResponseEntity<ApiResponse<ComplianceReportSummaryDto>> generateCompanyComplianceReport(
            @PathVariable Long companyId,
            @Valid @RequestBody ComplianceReportRequestDto request,
            Authentication authentication
    ) {
        log.info("Generate company compliance report companyId={}, type={}", companyId, request.getReportType());
        request.setCompanyId(companyId);
        ComplianceReportSummaryDto summary = auditExplorerService.generateComplianceReport(authentication, request);
        return ResponseEntity.ok(ApiResponse.success("Company compliance report generated successfully", summary));
    }

    @GetMapping("/reports/{reportReference}/download")
    public ResponseEntity<byte[]> downloadCompanyComplianceReport(
            @PathVariable Long companyId,
            @PathVariable String reportReference,
            Authentication authentication
    ) {
        log.info("Download company compliance report companyId={}, ref={}", companyId, reportReference);
        byte[] data = auditExplorerService.exportReportData(authentication, reportReference);

        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType("text/csv"))
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + reportReference + ".csv\"")
                .body(data);
    }
}

