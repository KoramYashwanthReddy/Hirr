package com.hyrrapp.modules.billing.audit;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.billing.audit.dto.*;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping({"/api/v1/admin/billing/audit", "/api/super-admin/billing/audit-trail"})
@PreAuthorize("hasAnyRole('ADMIN', 'SYSTEM_ADMIN', 'SUPER_ADMIN')")
@RequiredArgsConstructor
public class SuperAdminBillingAuditController {

    private final BillingAuditTrailService auditTrailService;
    private final AuditIntegrityService auditIntegrityService;

    @GetMapping("/metrics")
    public ResponseEntity<ApiResponse<AuditMetricsOverviewDto>> getAuditMetrics() {
        return ResponseEntity.ok(ApiResponse.success("Audit metrics retrieved", auditTrailService.getMetricsOverview()));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<Page<BillingAuditLogDto>>> searchEvents(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String action,
            @RequestParam(required = false) String outcome,
            @RequestParam(required = false) String severity,
            @RequestParam(required = false) String eventCategory,
            @RequestParam(required = false) Long billingAccountId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime endDate,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        PageRequest pageRequest = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        Page<BillingAuditLogDto> result = auditTrailService.searchEvents(
                search, action, outcome, severity, eventCategory, billingAccountId, startDate, endDate, pageRequest
        );
        return ResponseEntity.ok(ApiResponse.success("Audit events retrieved", result));
    }

    @GetMapping("/{eventId}")
    public ResponseEntity<ApiResponse<BillingAuditLogDto>> getEventByEventId(
            @PathVariable String eventId
    ) {
        return ResponseEntity.ok(ApiResponse.success("Audit event details retrieved", auditTrailService.getEventByEventId(eventId)));
    }

    @GetMapping("/resources/{resourceType}/{resourceId}")
    public ResponseEntity<ApiResponse<AuditResourceTimelineDto>> getResourceTimeline(
            @PathVariable String resourceType,
            @PathVariable String resourceId
    ) {
        return ResponseEntity.ok(ApiResponse.success("Resource history timeline retrieved",
                auditTrailService.getResourceTimeline(resourceType, resourceId)));
    }

    @PostMapping("/integrity/verify")
    public ResponseEntity<ApiResponse<AuditIntegrityVerificationResultDto>> verifyIntegrity(
            @RequestBody(required = false) AuditIntegrityVerificationRequest request,
            Authentication auth
    ) {
        AuditIntegrityVerificationResultDto result = auditIntegrityService.verifyIntegrity(request, auth);
        return ResponseEntity.ok(ApiResponse.success("Audit integrity verification completed", result));
    }

    @GetMapping("/integrity/verification-runs")
    public ResponseEntity<ApiResponse<List<AuditIntegrityRunEntity>>> getVerificationRuns() {
        return ResponseEntity.ok(ApiResponse.success("Integrity verification runs retrieved",
                auditIntegrityService.getRecentVerificationRuns()));
    }

    @GetMapping("/integrity/verification-runs/{runId}")
    public ResponseEntity<ApiResponse<AuditIntegrityRunEntity>> getVerificationRunByRunId(@PathVariable String runId) {
        return auditIntegrityService.getVerificationRunByRunId(runId)
                .map(run -> ResponseEntity.ok(ApiResponse.success("Verification run retrieved", run)))
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/integrity/records/{eventId}")
    public ResponseEntity<ApiResponse<AuditIntegrityVerificationResultDto>> verifyRecordIntegrity(@PathVariable String eventId) {
        return ResponseEntity.ok(ApiResponse.success("Record cryptographic integrity verified",
                auditIntegrityService.verifyRecordIntegrity(eventId)));
    }

    @GetMapping("/export")
    public ResponseEntity<byte[]> exportAuditLogsCsv(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String action,
            @RequestParam(required = false) String outcome,
            @RequestParam(required = false) String severity,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime endDate,
            Authentication auth
    ) {
        byte[] csv = auditTrailService.exportAuditLogsCsv(search, action, outcome, severity, startDate, endDate, auth);
        String filename = "billing-audit-trail-" + System.currentTimeMillis() + ".csv";
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
                .contentType(MediaType.parseMediaType("text/csv"))
                .body(csv);
    }
}
