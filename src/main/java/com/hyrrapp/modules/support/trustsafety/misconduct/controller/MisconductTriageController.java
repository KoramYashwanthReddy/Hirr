package com.hyrrapp.modules.support.trustsafety.misconduct.controller;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.trustsafety.misconduct.dto.*;
import com.hyrrapp.modules.support.trustsafety.misconduct.service.MisconductTriageService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/support/trust-safety/report-triage")
@RequiredArgsConstructor
public class MisconductTriageController {

    private final MisconductTriageService triageService;

    @GetMapping("/dashboard")
    @PreAuthorize("@supportSecurityEvaluator.canViewTrustSafetyDashboard()")
    public ResponseEntity<MisconductDashboardStatsDto> getDashboardStats() {
        return ResponseEntity.ok(triageService.getDashboardStats());
    }

    @GetMapping("/queue")
    @PreAuthorize("@supportSecurityEvaluator.canViewTrustSafetyDashboard()")
    public ResponseEntity<Page<MisconductReportTriageResponse>> getQueueReports(
            @RequestParam(required = false, defaultValue = "ALL_REPORTS") String queue,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "DESC") String direction) {
        Sort sort = Sort.by(Sort.Direction.fromString(direction), sortBy);
        Pageable pageable = PageRequest.of(page, size, sort);
        return ResponseEntity.ok(triageService.getQueueReports(queue, pageable));
    }

    @GetMapping("/{reportId}")
    @PreAuthorize("@supportSecurityEvaluator.canViewTrustSafetyDashboard()")
    public ResponseEntity<MisconductReportTriageResponse> getReportDetails(
            @PathVariable Long reportId,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(triageService.getReportDetails(reportId, principal));
    }

    @PostMapping("/{reportId}/decisions")
    @PreAuthorize("@supportSecurityEvaluator.canTriageMisconductReport()")
    public ResponseEntity<MisconductReportTriageResponse> recordTriageDecision(
            @PathVariable Long reportId,
            @Valid @RequestBody RecordTriageDecisionRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(triageService.recordTriageDecision(reportId, request, principal));
    }

    @PostMapping("/{reportId}/assign")
    @PreAuthorize("@supportSecurityEvaluator.canAssignMisconductReport()")
    public ResponseEntity<MisconductReportTriageResponse> assignReport(
            @PathVariable Long reportId,
            @Valid @RequestBody AssignReportRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(triageService.assignReport(reportId, request, principal));
    }

    @PostMapping("/{reportId}/escalate")
    @PreAuthorize("@supportSecurityEvaluator.canEscalateMisconductReport()")
    public ResponseEntity<MisconductReportTriageResponse> escalateReport(
            @PathVariable Long reportId,
            @Valid @RequestBody EscalateReportRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(triageService.escalateReport(reportId, request, principal));
    }

    @PostMapping("/{reportId}/link-investigation")
    @PreAuthorize("@supportSecurityEvaluator.canLinkMisconductReport()")
    public ResponseEntity<MisconductReportTriageResponse> linkInvestigation(
            @PathVariable Long reportId,
            @Valid @RequestBody LinkInvestigationRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(triageService.linkInvestigation(reportId, request, principal));
    }

    @PostMapping("/{reportId}/close")
    @PreAuthorize("@supportSecurityEvaluator.canCloseMisconductReport()")
    public ResponseEntity<MisconductReportTriageResponse> closeReport(
            @PathVariable Long reportId,
            @Valid @RequestBody CloseReportRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(triageService.closeReport(reportId, request, principal));
    }

    @PostMapping("/{reportId}/request-info")
    @PreAuthorize("@supportSecurityEvaluator.canRequestAdditionalReportInfo()")
    public ResponseEntity<ReportInfoRequestResponse> requestAdditionalInfo(
            @PathVariable Long reportId,
            @Valid @RequestBody CreateReportInfoRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(triageService.requestAdditionalInfo(reportId, request, principal));
    }

    @PostMapping("/{reportId}/notes")
    @PreAuthorize("@supportSecurityEvaluator.canAddReportInternalNote()")
    public ResponseEntity<ReportNoteResponse> addInternalNote(
            @PathVariable Long reportId,
            @Valid @RequestBody AddReportNoteRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(triageService.addInternalNote(reportId, request, principal));
    }
}

