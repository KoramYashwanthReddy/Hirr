package com.hyrrapp.modules.support.incident.review.controller;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.incident.review.dto.ReviewReportApprovalRequest;
import com.hyrrapp.modules.support.incident.review.dto.ReviewReportVersionResponse;
import com.hyrrapp.modules.support.incident.review.dto.SaveReportDraftRequest;
import com.hyrrapp.modules.support.incident.review.dto.SubmitReportForApprovalRequest;
import com.hyrrapp.modules.support.incident.review.service.ReviewReportService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/support/incident-reviews/{reviewId}/reports")
@RequiredArgsConstructor
public class ReviewReportController {

    private final ReviewReportService reportService;

    @PostMapping("/draft")
    @PreAuthorize("@supportSecurityEvaluator.canDraftReviewReport(principal)")
    public ResponseEntity<ReviewReportVersionResponse> saveReportDraft(
            @PathVariable Long reviewId,
            @Valid @RequestBody SaveReportDraftRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        String actorId = resolveActorId(principal);
        return ResponseEntity.status(HttpStatus.CREATED).body(reportService.saveReportDraft(reviewId, request, actorId));
    }

    @PostMapping("/submit")
    @PreAuthorize("@supportSecurityEvaluator.canDraftReviewReport(principal)")
    public ResponseEntity<ReviewReportVersionResponse> submitReportForApproval(
            @PathVariable Long reviewId,
            @RequestBody(required = false) SubmitReportForApprovalRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        String actorId = resolveActorId(principal);
        SubmitReportForApprovalRequest subReq = request != null ? request : new SubmitReportForApprovalRequest();
        return ResponseEntity.ok(reportService.submitReportForApproval(reviewId, subReq, actorId));
    }

    @PostMapping("/approval")
    @PreAuthorize("@supportSecurityEvaluator.canApproveReviewReport(principal)")
    public ResponseEntity<ReviewReportVersionResponse> processReportApproval(
            @PathVariable Long reviewId,
            @Valid @RequestBody ReviewReportApprovalRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        String actorId = resolveActorId(principal);
        return ResponseEntity.ok(reportService.processReportApproval(reviewId, request, actorId));
    }

    @GetMapping("/latest")
    @PreAuthorize("@supportSecurityEvaluator.canViewPostIncidentReviews(principal)")
    public ResponseEntity<ReviewReportVersionResponse> getLatestReport(
            @PathVariable Long reviewId) {
        return ResponseEntity.ok(reportService.getLatestReport(reviewId));
    }

    @GetMapping("/history")
    @PreAuthorize("@supportSecurityEvaluator.canViewPostIncidentReviews(principal)")
    public ResponseEntity<List<ReviewReportVersionResponse>> getReportVersionHistory(
            @PathVariable Long reviewId) {
        return ResponseEntity.ok(reportService.getReportVersionHistory(reviewId));
    }

    @GetMapping("/version/{versionNumber}")
    @PreAuthorize("@supportSecurityEvaluator.canViewPostIncidentReviews(principal)")
    public ResponseEntity<ReviewReportVersionResponse> getReportByVersion(
            @PathVariable Long reviewId,
            @PathVariable Integer versionNumber) {
        return ResponseEntity.ok(reportService.getReportByVersion(reviewId, versionNumber));
    }

    private String resolveActorId(UserPrincipal principal) {
        if (principal != null && principal.getId() != null) {
            return String.valueOf(principal.getId());
        }
        return principal != null ? principal.getUsername() : "SYSTEM";
    }
}

