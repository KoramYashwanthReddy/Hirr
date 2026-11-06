package com.hyrrapp.modules.resumeintelligence.candidate.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.resumeintelligence.candidate.dto.CandidateResumeIntelligenceDashboardDto;
import com.hyrrapp.modules.resumeintelligence.candidate.dto.ResumeIntelligenceDetailDto;
import com.hyrrapp.modules.resumeintelligence.candidate.service.CandidateResumeIntelligenceService;
import com.hyrrapp.modules.resumeintelligence.orchestration.dto.ResumeProcessingJobDto;
import com.hyrrapp.modules.resumeintelligence.review.dto.ApproveReviewRequest;
import com.hyrrapp.modules.resumeintelligence.review.dto.ResumeStagingProfileDto;
import com.hyrrapp.modules.resumeintelligence.review.dto.SaveReviewDraftRequest;
import com.hyrrapp.modules.resumeintelligence.review.dto.SubmitReviewRequest;
import com.hyrrapp.modules.resumeintelligence.review.service.ResumeExtractionStagingService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@Slf4j
@RestController
@RequestMapping({"/api/v1/candidates/me/resume-intelligence", "/api/candidates/me/resume-intelligence"})
@RequiredArgsConstructor
@PreAuthorize("isAuthenticated()")
public class CandidateResumeIntelligenceController {

    private final CandidateResumeIntelligenceService intelligenceService;
    private final ObjectProvider<ResumeExtractionStagingService> stagingServiceProvider;

    @GetMapping("/dashboard")
    public ResponseEntity<ApiResponse<CandidateResumeIntelligenceDashboardDto>> getDashboard(
            @AuthenticationPrincipal UserPrincipal principal) {
        log.info("Candidate {} retrieving resume intelligence dashboard", principal.getId());
        CandidateResumeIntelligenceDashboardDto dashboard = intelligenceService.getDashboard(principal);
        return ResponseEntity.ok(ApiResponse.success("Resume intelligence dashboard retrieved successfully", dashboard));
    }

    @GetMapping("/resumes/{documentId}")
    public ResponseEntity<ApiResponse<ResumeIntelligenceDetailDto>> getResumeIntelligenceDetail(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long documentId) {
        log.info("Candidate {} retrieving intelligence detail for resume document {}", principal.getId(), documentId);
        ResumeIntelligenceDetailDto detail = intelligenceService.getResumeIntelligenceDetail(principal, documentId);
        return ResponseEntity.ok(ApiResponse.success("Resume intelligence details retrieved successfully", detail));
    }

    @PostMapping("/resumes/{documentId}/retry")
    public ResponseEntity<ApiResponse<ResumeProcessingJobDto>> retryProcessing(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long documentId) {
        log.info("Candidate {} retrying processing for resume document {}", principal.getId(), documentId);
        ResumeProcessingJobDto job = intelligenceService.retryProcessing(principal, documentId);
        return ResponseEntity.ok(ApiResponse.success("Resume processing retry scheduled successfully", job));
    }

    @PostMapping("/resumes/{documentId}/stages/create")
    public ResponseEntity<ApiResponse<ResumeStagingProfileDto>> createOrGetStaging(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long documentId) {
        log.info("Candidate {} requesting extraction staging for document {}", principal.getId(), documentId);
        ResumeExtractionStagingService stagingService = stagingServiceProvider.getIfAvailable();
        if (stagingService == null) {
            return ResponseEntity.badRequest().body(ApiResponse.error("Extraction staging service is not available"));
        }
        ResumeStagingProfileDto staging = stagingService.createOrGetStaging(principal, documentId);
        return ResponseEntity.ok(ApiResponse.success("Extraction staging retrieved successfully", staging));
    }

    @PutMapping("/staging/{stagingId}/draft")
    public ResponseEntity<ApiResponse<ResumeStagingProfileDto>> saveDraft(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long stagingId,
            @Valid @RequestBody SaveReviewDraftRequest request) {
        log.info("Candidate {} saving review draft corrections for staging {}", principal.getId(), stagingId);
        ResumeExtractionStagingService stagingService = stagingServiceProvider.getIfAvailable();
        if (stagingService == null) {
            return ResponseEntity.badRequest().body(ApiResponse.error("Extraction staging service is not available"));
        }
        ResumeStagingProfileDto updated = stagingService.saveDraft(principal, stagingId, request);
        return ResponseEntity.ok(ApiResponse.success("Review draft saved successfully", updated));
    }

    @PostMapping("/staging/{stagingId}/submit")
    public ResponseEntity<ApiResponse<ResumeStagingProfileDto>> submitReview(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long stagingId,
            @Valid @RequestBody SubmitReviewRequest request) {
        log.info("Candidate {} submitting review for staging {}", principal.getId(), stagingId);
        ResumeExtractionStagingService stagingService = stagingServiceProvider.getIfAvailable();
        if (stagingService == null) {
            return ResponseEntity.badRequest().body(ApiResponse.error("Extraction staging service is not available"));
        }
        ResumeStagingProfileDto submitted = stagingService.submitReview(principal, stagingId, request);
        return ResponseEntity.ok(ApiResponse.success("Review submitted for approval", submitted));
    }

    @PostMapping("/staging/{stagingId}/approve")
    public ResponseEntity<ApiResponse<ResumeStagingProfileDto>> approveReview(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long stagingId,
            @Valid @RequestBody ApproveReviewRequest request) {
        log.info("Candidate {} approving staging review {} and triggering profile enrichment", principal.getId(), stagingId);
        ResumeExtractionStagingService stagingService = stagingServiceProvider.getIfAvailable();
        if (stagingService == null) {
            return ResponseEntity.badRequest().body(ApiResponse.error("Extraction staging service is not available"));
        }
        ResumeStagingProfileDto approved = stagingService.approveReview(principal, stagingId, request);
        return ResponseEntity.ok(ApiResponse.success("Review approved and candidate profile enriched", approved));
    }
}

