package com.hyrrapp.modules.resumeintelligence.review.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.resumeintelligence.review.dto.*;
import com.hyrrapp.modules.resumeintelligence.review.service.ResumeExtractionStagingService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * REST Controller for Resume Intelligence Module 15: Extraction Staging, Candidate Review & Approval Workflow.
 * Exposes endpoints for managing staging records, candidate corrections, draft saves, submissions,
 * approvals with atomic candidate profile publishing, and immutable audit logs.
 */
@Slf4j
@RestController
@RequestMapping({"/api/v1/resume-review", "/api/resume-review"})
@RequiredArgsConstructor
public class ResumeReviewController {

    private final ResumeExtractionStagingService stagingService;

    @PostMapping("/stages/create")
    public ResponseEntity<ApiResponse<ResumeStagingProfileDto>> createOrGetStaging(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam("documentId") Long documentId) {
        log.info("Creating or retrieving extraction staging for user {} document {}", principal.getId(), documentId);
        ResumeStagingProfileDto dto = stagingService.createOrGetStaging(principal, documentId);
        return ResponseEntity.ok(ApiResponse.success("Extraction staging retrieved or created successfully", dto));
    }

    @GetMapping("/{stagingId}")
    public ResponseEntity<ApiResponse<ResumeStagingProfileDto>> getStagingById(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable("stagingId") Long stagingId) {
        log.debug("Retrieving staging id {} for user {}", stagingId, principal.getId());
        ResumeStagingProfileDto dto = stagingService.getStagingById(principal, stagingId);
        return ResponseEntity.ok(ApiResponse.success("Staging retrieved successfully", dto));
    }

    @GetMapping("/document/{documentId}")
    public ResponseEntity<ApiResponse<ResumeStagingProfileDto>> getLatestStagingForDocument(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable("documentId") Long documentId) {
        log.debug("Retrieving latest staging for document {} user {}", documentId, principal.getId());
        ResumeStagingProfileDto dto = stagingService.getLatestStagingForDocument(principal, documentId);
        return ResponseEntity.ok(ApiResponse.success("Latest staging for document retrieved successfully", dto));
    }

    @GetMapping("/version/{versionId}")
    public ResponseEntity<ApiResponse<ResumeStagingProfileDto>> getStagingByVersionId(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable("versionId") Long versionId) {
        log.debug("Retrieving staging for version {} user {}", versionId, principal.getId());
        ResumeStagingProfileDto dto = stagingService.getStagingByVersionId(principal, versionId);
        return ResponseEntity.ok(ApiResponse.success("Staging for version retrieved successfully", dto));
    }

    @GetMapping("/my-reviews")
    public ResponseEntity<ApiResponse<List<ResumeStagingProfileDto>>> listMyStagings(
            @AuthenticationPrincipal UserPrincipal principal) {
        log.debug("Listing all staging reviews for user {}", principal.getId());
        List<ResumeStagingProfileDto> reviews = stagingService.listMyStagings(principal);
        return ResponseEntity.ok(ApiResponse.success("Candidate review staging list retrieved successfully", reviews));
    }

    @PostMapping("/{stagingId}/start")
    public ResponseEntity<ApiResponse<ResumeStagingProfileDto>> startReview(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable("stagingId") Long stagingId) {
        log.info("Candidate {} starting review on staging {}", principal.getId(), stagingId);
        ResumeStagingProfileDto dto = stagingService.startReview(principal, stagingId);
        return ResponseEntity.ok(ApiResponse.success("Review initiated successfully", dto));
    }

    @PutMapping("/{stagingId}/draft")
    public ResponseEntity<ApiResponse<ResumeStagingProfileDto>> saveDraft(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable("stagingId") Long stagingId,
            @RequestBody SaveReviewDraftRequest request) {
        log.info("Candidate {} saving draft for staging {}", principal.getId(), stagingId);
        ResumeStagingProfileDto dto = stagingService.saveDraft(principal, stagingId, request);
        return ResponseEntity.ok(ApiResponse.success("Review draft saved successfully", dto));
    }

    @PostMapping("/{stagingId}/submit")
    public ResponseEntity<ApiResponse<ResumeStagingProfileDto>> submitReview(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable("stagingId") Long stagingId,
            @RequestBody SubmitReviewRequest request) {
        log.info("Candidate {} submitting review for staging {}", principal.getId(), stagingId);
        ResumeStagingProfileDto dto = stagingService.submitReview(principal, stagingId, request);
        return ResponseEntity.ok(ApiResponse.success("Review submitted successfully", dto));
    }

    @PostMapping("/{stagingId}/approve")
    public ResponseEntity<ApiResponse<ResumeStagingProfileDto>> approveReview(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable("stagingId") Long stagingId,
            @RequestBody(required = false) ApproveReviewRequest request) {
        log.info("Candidate {} approving review and publishing to profile for staging {}", principal.getId(), stagingId);
        if (request == null) {
            request = new ApproveReviewRequest();
        }
        ResumeStagingProfileDto dto = stagingService.approveReview(principal, stagingId, request);
        return ResponseEntity.ok(ApiResponse.success("Review approved and published to candidate profile successfully", dto));
    }

    @PostMapping("/{stagingId}/request-changes")
    public ResponseEntity<ApiResponse<ResumeStagingProfileDto>> requestChanges(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable("stagingId") Long stagingId,
            @RequestBody RequestChangesRequest request) {
        log.info("User {} requesting changes on staging {}", principal.getId(), stagingId);
        ResumeStagingProfileDto dto = stagingService.requestChanges(principal, stagingId, request);
        return ResponseEntity.ok(ApiResponse.success("Changes requested successfully", dto));
    }

    @GetMapping("/{stagingId}/history")
    public ResponseEntity<ApiResponse<List<ReviewAuditEventDto>>> getReviewHistory(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable("stagingId") Long stagingId) {
        log.debug("Retrieving review audit history for staging {} by user {}", stagingId, principal.getId());
        List<ReviewAuditEventDto> history = stagingService.getReviewHistory(principal, stagingId);
        return ResponseEntity.ok(ApiResponse.success("Review history retrieved successfully", history));
    }
}

