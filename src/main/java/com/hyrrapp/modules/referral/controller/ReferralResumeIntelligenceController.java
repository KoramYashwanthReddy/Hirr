package com.hyrrapp.modules.referral.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.referral.dto.*;
import com.hyrrapp.modules.referral.service.ReferralResumeIntelligenceService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Slf4j
@RestController
@RequestMapping("/api/v1/referral/resume-intelligence")
@RequiredArgsConstructor
@PreAuthorize("isAuthenticated()")
public class ReferralResumeIntelligenceController {

    private final ReferralResumeIntelligenceService referralResumeIntelligenceService;

    /**
     * Retrieves resume processing status, pipeline progress, and linkage details for a referral submission.
     */
    @GetMapping("/status/{submissionId}")
    public ResponseEntity<ApiResponse<ResumeProcessingStatusDto>> getStatus(
            @PathVariable Long submissionId,
            @AuthenticationPrincipal UserPrincipal principal) {
        log.info("User {} fetching resume intelligence status for submission ID {}", principal != null ? principal.getId() : null, submissionId);
        ResumeProcessingStatusDto status = referralResumeIntelligenceService.getReferralResumeStatus(submissionId, principal);
        return ResponseEntity.ok(ApiResponse.success("Resume processing status retrieved successfully", status));
    }

    /**
     * Retrieves extracted structured resume profile (contact, experience, qualifications, quality score) for a submission.
     */
    @GetMapping("/profile/{submissionId}")
    public ResponseEntity<ApiResponse<ExtractedResumeProfileDto>> getProfile(
            @PathVariable Long submissionId,
            @AuthenticationPrincipal UserPrincipal principal) {
        log.info("User {} fetching extracted resume profile for submission ID {}", principal != null ? principal.getId() : null, submissionId);
        ExtractedResumeProfileDto profile = referralResumeIntelligenceService.getReferralResumeProfile(submissionId, principal);
        return ResponseEntity.ok(ApiResponse.success("Extracted resume profile retrieved successfully", profile));
    }

    /**
     * Retrieves normalized canonical skills with categories, taxonomy IDs, and complementary skill links.
     */
    @GetMapping("/skills/{submissionId}")
    public ResponseEntity<ApiResponse<List<NormalizedSkillDto>>> getSkills(
            @PathVariable Long submissionId,
            @AuthenticationPrincipal UserPrincipal principal) {
        log.info("User {} fetching normalized skills for submission ID {}", principal != null ? principal.getId() : null, submissionId);
        List<NormalizedSkillDto> skills = referralResumeIntelligenceService.getReferralResumeSkills(submissionId, principal);
        return ResponseEntity.ok(ApiResponse.success("Normalized canonical skills retrieved successfully", skills));
    }

    /**
     * Triggers an authorized retry or reprocessing of candidate resume intelligence for a referral submission.
     */
    @PostMapping("/reprocess/{submissionId}")
    public ResponseEntity<ApiResponse<ResumeProcessingStatusDto>> reprocess(
            @PathVariable Long submissionId,
            @RequestBody(required = false) ReprocessResumeRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        log.info("User {} requesting reprocess for submission ID {}", principal != null ? principal.getId() : null, submissionId);
        ResumeProcessingStatusDto updated = referralResumeIntelligenceService.reprocessReferralResume(submissionId, request, principal);
        return ResponseEntity.ok(ApiResponse.success("Resume reprocessing scheduled successfully", updated));
    }

    /**
     * Explicitly links a candidate's resume document to a referral submission.
     */
    @PostMapping("/link")
    public ResponseEntity<ApiResponse<ResumeProcessingStatusDto>> linkResume(
            @Valid @RequestBody ReferralResumeLinkRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        log.info("User {} linking resume document {} to submission {}", principal != null ? principal.getId() : null,
                request.getDocumentId(), request.getSubmissionId());
        ResumeProcessingStatusDto linked = referralResumeIntelligenceService.linkCandidateResume(request, principal);
        return ResponseEntity.ok(ApiResponse.success("Resume linked to referral submission successfully", linked));
    }

    /**
     * Retrieves all resume documents and their processing status for the authenticated candidate.
     */
    @GetMapping("/candidate/resumes")
    public ResponseEntity<ApiResponse<List<ResumeProcessingStatusDto>>> getCandidateResumes(
            @AuthenticationPrincipal UserPrincipal principal) {
        log.info("Candidate {} fetching their resumes processing status", principal != null ? principal.getId() : null);
        List<ResumeProcessingStatusDto> resumes = referralResumeIntelligenceService.getCandidateResumes(principal);
        return ResponseEntity.ok(ApiResponse.success("Candidate resumes retrieved successfully", resumes));
    }
}

