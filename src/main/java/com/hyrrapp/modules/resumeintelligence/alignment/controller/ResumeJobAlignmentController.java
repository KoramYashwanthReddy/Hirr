package com.hyrrapp.modules.resumeintelligence.alignment.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.resumeintelligence.alignment.dto.EligibleJobSummaryDto;
import com.hyrrapp.modules.resumeintelligence.alignment.dto.ResumeJobAlignmentRequest;
import com.hyrrapp.modules.resumeintelligence.alignment.dto.ResumeJobAlignmentResultDto;
import com.hyrrapp.modules.resumeintelligence.alignment.service.ResumeJobAlignmentService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Module 22: REST Controller for Resume-to-Job Requirement Alignment & Skills Gap Analysis.
 * Serves candidate self-assessment and authorized recruiter candidate-to-job inspection.
 */
@Slf4j
@RestController
@RequiredArgsConstructor
public class ResumeJobAlignmentController {

    private final ResumeJobAlignmentService alignmentService;

    /**
     * Retrieves active job opportunities eligible for candidate requirement alignment analysis.
     */
    @GetMapping("/api/v1/candidates/me/resume-intelligence/jobs/eligible")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<List<EligibleJobSummaryDto>>> getEligibleJobs(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(required = false) String query,
            @RequestParam(defaultValue = "20") int limit
    ) {
        List<EligibleJobSummaryDto> jobs = alignmentService.getEligibleJobs(principal, query, limit);
        return ResponseEntity.ok(ApiResponse.success("Eligible jobs retrieved successfully", jobs));
    }

    /**
     * Analyzes candidate's selected resume (or confirmed profile) against a specific job posting.
     */
    @PostMapping("/api/v1/candidates/me/resume-intelligence/jobs/{jobId}/alignment")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<ResumeJobAlignmentResultDto>> analyzeJobAlignmentPost(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long jobId,
            @RequestBody(required = false) ResumeJobAlignmentRequest request
    ) {
        Long documentId = (request != null) ? request.getDocumentId() : null;
        log.info("Candidate {} analyzing requirement alignment for job {} (docId: {})", principal.getId(), jobId, documentId);
        ResumeJobAlignmentResultDto result = alignmentService.analyzeAlignment(principal, jobId, documentId, null);
        return ResponseEntity.ok(ApiResponse.success("Requirement alignment evaluated successfully", result));
    }

    /**
     * Convenience GET endpoint for candidate requirement alignment analysis.
     */
    @GetMapping("/api/v1/candidates/me/resume-intelligence/jobs/{jobId}/alignment")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<ResumeJobAlignmentResultDto>> analyzeJobAlignmentGet(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long jobId,
            @RequestParam(required = false) Long documentId
    ) {
        log.info("Candidate {} evaluating requirement alignment for job {} (docId: {})", principal.getId(), jobId, documentId);
        ResumeJobAlignmentResultDto result = alignmentService.analyzeAlignment(principal, jobId, documentId, null);
        return ResponseEntity.ok(ApiResponse.success("Requirement alignment evaluated successfully", result));
    }

    /**
     * Authorized recruiter requirement alignment inspection for a candidate.
     */
    @GetMapping("/api/v1/recruiter/jobs/{jobId}/candidates/{candidateId}/alignment")
    @PreAuthorize("hasAnyRole('RECRUITER', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<ResumeJobAlignmentResultDto>> analyzeCandidateAlignmentForRecruiter(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long jobId,
            @PathVariable Long candidateId
    ) {
        log.info("Recruiter {} evaluating requirement alignment for candidate {} against job {}", principal.getId(), candidateId, jobId);
        ResumeJobAlignmentResultDto result = alignmentService.analyzeCandidateAlignmentForRecruiter(principal, jobId, candidateId);
        return ResponseEntity.ok(ApiResponse.success("Candidate requirement alignment evaluated successfully", result));
    }
}

