package com.hyrrapp.modules.support.quality.controller;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.quality.dto.*;
import com.hyrrapp.modules.support.quality.service.*;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;

@Slf4j
@RestController
@RequestMapping("/api/v1/support/quality")
@RequiredArgsConstructor
public class SupportQualityController {

    private final QualityDashboardService dashboardService;
    private final QualityFormService formService;
    private final QualityReviewService reviewService;
    private final ResolutionAccuracyService accuracyService;
    private final QualityReviewDisputeService disputeService;
    private final QualityCalibrationService calibrationService;
    private final AgentScorecardService scorecardService;

    // =========================================================================
    // 1. Dashboard Metrics
    // =========================================================================

    @GetMapping("/dashboard")
    @PreAuthorize("@supportSecurity.canViewSupportQuality()")
    public ResponseEntity<QualityDashboardMetricsDto> getDashboardMetrics() {
        return ResponseEntity.ok(dashboardService.getDashboardMetrics());
    }

    // =========================================================================
    // 2. Evaluation Forms & Versions
    // =========================================================================

    @GetMapping("/forms")
    @PreAuthorize("@supportSecurity.canViewSupportQuality()")
    public ResponseEntity<List<QualityFormDto>> listForms() {
        return ResponseEntity.ok(formService.listForms());
    }

    @GetMapping("/forms/{id}")
    @PreAuthorize("@supportSecurity.canViewSupportQuality()")
    public ResponseEntity<QualityFormDto> getForm(@PathVariable("id") String formId) {
        return ResponseEntity.ok(formService.getForm(formId));
    }

    @PostMapping("/forms")
    @PreAuthorize("@supportSecurity.canManageQualityForms()")
    public ResponseEntity<QualityFormDto> createForm(
            @Valid @RequestBody CreateQualityFormRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.status(HttpStatus.CREATED).body(formService.createForm(request, principal));
    }

    @PutMapping("/forms/{id}")
    @PreAuthorize("@supportSecurity.canManageQualityForms()")
    public ResponseEntity<QualityFormDto> updateForm(
            @PathVariable("id") String formId,
            @Valid @RequestBody UpdateQualityFormRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(formService.updateForm(formId, request, principal));
    }

    @PostMapping("/forms/{id}/publish")
    @PreAuthorize("@supportSecurity.canManageQualityForms()")
    public ResponseEntity<QualityFormDto> publishForm(
            @PathVariable("id") String formId,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(formService.publishForm(formId, principal));
    }

    @PostMapping("/forms/{id}/retire")
    @PreAuthorize("@supportSecurity.canManageQualityForms()")
    public ResponseEntity<QualityFormDto> retireForm(
            @PathVariable("id") String formId,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(formService.retireForm(formId, principal));
    }

    @GetMapping("/forms/{id}/versions")
    @PreAuthorize("@supportSecurity.canViewSupportQuality()")
    public ResponseEntity<List<QualityFormVersionDto>> getFormVersions(@PathVariable("id") String formId) {
        return ResponseEntity.ok(formService.getFormVersions(formId));
    }

    @GetMapping("/forms/{id}/versions/{versionNumber}")
    @PreAuthorize("@supportSecurity.canViewSupportQuality()")
    public ResponseEntity<QualityFormVersionDto> getFormVersion(
            @PathVariable("id") String formId,
            @PathVariable("versionNumber") Integer versionNumber) {
        return ResponseEntity.ok(formService.getFormVersion(formId, versionNumber));
    }

    // =========================================================================
    // 3. Quality Reviews & Execution
    // =========================================================================

    @GetMapping("/reviews")
    @PreAuthorize("@supportSecurity.canViewSupportQuality()")
    public ResponseEntity<Page<QualityReviewDto>> searchReviews(
            @RequestParam(name = "query", required = false) String query,
            @RequestParam(name = "status", required = false, defaultValue = "ALL") String status,
            @RequestParam(name = "agentId", required = false) Long agentId,
            @RequestParam(name = "reviewerId", required = false) Long reviewerId,
            @RequestParam(name = "accuracy", required = false, defaultValue = "ALL") String accuracy,
            @RequestParam(name = "companyId", required = false) Long companyId,
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "20") int size,
            @RequestParam(name = "sortBy", defaultValue = "assignedAt") String sortBy,
            @RequestParam(name = "direction", defaultValue = "DESC") String direction) {

        Sort sort = Sort.by(Sort.Direction.fromString(direction), sortBy);
        Pageable pageable = PageRequest.of(page, size, sort);
        return ResponseEntity.ok(reviewService.searchReviews(query, status, agentId, reviewerId, accuracy, companyId, pageable));
    }

    @GetMapping("/reviews/{id}")
    @PreAuthorize("@supportSecurity.canViewSupportQuality()")
    public ResponseEntity<QualityReviewDto> getReview(@PathVariable("id") String reviewId) {
        return ResponseEntity.ok(reviewService.getReview(reviewId));
    }

    @GetMapping("/reviews/ticket/{ticketReference}")
    @PreAuthorize("@supportSecurity.canViewSupportQuality()")
    public ResponseEntity<List<QualityReviewDto>> getReviewsForTicket(@PathVariable("ticketReference") String ticketReference) {
        return ResponseEntity.ok(reviewService.getReviewsForTicket(ticketReference));
    }

    @PostMapping("/reviews")
    @PreAuthorize("@supportSecurity.canAssignQualityReviews()")
    public ResponseEntity<QualityReviewDto> assignReview(
            @Valid @RequestBody AssignQualityReviewRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.status(HttpStatus.CREATED).body(reviewService.assignReview(request, principal));
    }

    @PutMapping("/reviews/{id}/draft")
    @PreAuthorize("@supportSecurity.canPerformQualityReview()")
    public ResponseEntity<QualityReviewDto> saveDraft(
            @PathVariable("id") String reviewId,
            @Valid @RequestBody SaveReviewDraftRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(reviewService.saveDraft(reviewId, request, principal));
    }

    @PostMapping("/reviews/{id}/submit")
    @PreAuthorize("@supportSecurity.canPerformQualityReview()")
    public ResponseEntity<QualityReviewDto> submitReview(
            @PathVariable("id") String reviewId,
            @Valid @RequestBody SubmitQualityReviewRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(reviewService.submitReview(reviewId, request, principal));
    }

    @PostMapping("/reviews/{id}/approve")
    @PreAuthorize("@supportSecurity.canApproveQualityReview()")
    public ResponseEntity<QualityReviewDto> approveReview(
            @PathVariable("id") String reviewId,
            @RequestBody(required = false) ApproveQualityReviewRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(reviewService.approveReview(reviewId, request, principal));
    }

    @PostMapping("/reviews/{id}/reject")
    @PreAuthorize("@supportSecurity.canApproveQualityReview()")
    public ResponseEntity<QualityReviewDto> rejectReview(
            @PathVariable("id") String reviewId,
            @Valid @RequestBody RejectQualityReviewRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(reviewService.rejectReview(reviewId, request, principal));
    }

    @GetMapping("/reviews/{id}/responses")
    @PreAuthorize("@supportSecurity.canViewSupportQuality()")
    public ResponseEntity<List<QualityCriterionResponseDto>> getCriterionResponses(@PathVariable("id") String reviewId) {
        return ResponseEntity.ok(reviewService.getCriterionResponses(reviewId));
    }

    // =========================================================================
    // 4. Resolution Accuracy
    // =========================================================================

    @PostMapping("/reviews/{id}/accuracy")
    @PreAuthorize("@supportSecurity.canPerformQualityReview()")
    public ResponseEntity<QualityReviewDto> recordAccuracy(
            @PathVariable("id") String reviewId,
            @Valid @RequestBody RecordResolutionAccuracyRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(accuracyService.recordAccuracy(reviewId, request, principal));
    }

    // =========================================================================
    // 5. Review Disputes & Adjudication
    // =========================================================================

    @GetMapping("/disputes")
    @PreAuthorize("@supportSecurity.canViewSupportQuality()")
    public ResponseEntity<Page<QualityReviewDisputeDto>> searchDisputes(
            @RequestParam(name = "status", required = false, defaultValue = "ALL") String status,
            @RequestParam(name = "agentId", required = false) Long agentId,
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "20") int size) {
        Pageable pageable = PageRequest.of(page, size);
        return ResponseEntity.ok(disputeService.searchDisputes(status, agentId, pageable));
    }

    @GetMapping("/disputes/{id}")
    @PreAuthorize("@supportSecurity.canViewSupportQuality()")
    public ResponseEntity<QualityReviewDisputeDto> getDispute(@PathVariable("id") String disputeId) {
        return ResponseEntity.ok(disputeService.getDispute(disputeId));
    }

    @GetMapping("/reviews/{id}/disputes")
    @PreAuthorize("@supportSecurity.canViewSupportQuality()")
    public ResponseEntity<List<QualityReviewDisputeDto>> getDisputesForReview(@PathVariable("id") String reviewId) {
        return ResponseEntity.ok(disputeService.getDisputesForReview(reviewId));
    }

    @PostMapping("/reviews/{id}/disputes")
    @PreAuthorize("@supportSecurity.canDisputeQualityReview()")
    public ResponseEntity<QualityReviewDisputeDto> submitDispute(
            @PathVariable("id") String reviewId,
            @Valid @RequestBody CreateReviewDisputeRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.status(HttpStatus.CREATED).body(disputeService.submitDispute(reviewId, request, principal));
    }

    @PostMapping("/disputes/{id}/adjudicate")
    @PreAuthorize("@supportSecurity.canAdjudicateDispute()")
    public ResponseEntity<QualityReviewDisputeDto> adjudicateDispute(
            @PathVariable("id") String disputeId,
            @Valid @RequestBody AdjudicateDisputeRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(disputeService.adjudicateDispute(disputeId, request, principal));
    }

    // =========================================================================
    // 6. Reviewer Calibration Sessions
    // =========================================================================

    @GetMapping("/calibration")
    @PreAuthorize("@supportSecurity.canViewSupportQuality()")
    public ResponseEntity<Page<QualityCalibrationSessionDto>> listCalibrationSessions(
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "20") int size) {
        Pageable pageable = PageRequest.of(page, size);
        return ResponseEntity.ok(calibrationService.listCalibrationSessions(pageable));
    }

    @GetMapping("/calibration/{id}")
    @PreAuthorize("@supportSecurity.canViewSupportQuality()")
    public ResponseEntity<QualityCalibrationSessionDto> getCalibrationSession(@PathVariable("id") String sessionId) {
        return ResponseEntity.ok(calibrationService.getCalibrationSession(sessionId));
    }

    @PostMapping("/calibration")
    @PreAuthorize("@supportSecurity.canManageCalibrationSessions()")
    public ResponseEntity<QualityCalibrationSessionDto> createCalibrationSession(
            @Valid @RequestBody CreateCalibrationSessionRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.status(HttpStatus.CREATED).body(calibrationService.createCalibrationSession(request, principal));
    }

    @PostMapping("/calibration/{id}/comparisons")
    @PreAuthorize("@supportSecurity.canManageCalibrationSessions()")
    public ResponseEntity<QualityCalibrationSessionDto> recordComparisons(
            @PathVariable("id") String sessionId,
            @Valid @RequestBody RecordCalibrationComparisonRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(calibrationService.recordComparisons(sessionId, request, principal));
    }

    @PostMapping("/calibration/{id}/complete")
    @PreAuthorize("@supportSecurity.canManageCalibrationSessions()")
    public ResponseEntity<QualityCalibrationSessionDto> completeCalibrationSession(
            @PathVariable("id") String sessionId,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(calibrationService.completeCalibrationSession(sessionId, principal));
    }

    // =========================================================================
    // 7. Agent Scorecards
    // =========================================================================

    @GetMapping("/scorecards/agent/{agentId}")
    @PreAuthorize("@supportSecurity.canViewAgentScorecard()")
    public ResponseEntity<AgentScorecardDto> getAgentScorecard(
            @PathVariable("agentId") Long agentId,
            @RequestParam(name = "period", required = false, defaultValue = "LAST_30_DAYS") String reportingPeriod,
            @RequestParam(name = "startDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startDate,
            @RequestParam(name = "endDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime endDate) {
        return ResponseEntity.ok(scorecardService.getAgentScorecard(agentId, reportingPeriod, startDate, endDate));
    }
}

