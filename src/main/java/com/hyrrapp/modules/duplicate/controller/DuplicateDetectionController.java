package com.hyrrapp.modules.duplicate.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.duplicate.dto.*;
import com.hyrrapp.modules.duplicate.model.DuplicateMatchCategory;
import com.hyrrapp.modules.duplicate.service.DuplicateDetectionService;
import com.hyrrapp.modules.resumeintelligence.duplicate.enums.DuplicateReviewStatus;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@Slf4j
@RestController
@RequiredArgsConstructor
public class DuplicateDetectionController {

    private final DuplicateDetectionService duplicateDetectionService;

    private UserPrincipal extractPrincipal(Authentication authentication) {
        if (authentication != null && authentication.getPrincipal() instanceof UserPrincipal p) {
            return p;
        }
        return null;
    }

    // =========================================================================
    // 1. CANDIDATE DUPLICATE EVALUATION & RESULTS
    // =========================================================================

    @PostMapping({"/api/v1/candidates/{candidateId}/duplicate-checks", "/api/candidates/{candidateId}/duplicate-checks"})
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<DuplicateDetectionSummaryDto>> evaluateCandidateDuplicates(
            Authentication authentication,
            @PathVariable Long candidateId,
            @RequestBody(required = false) CandidateDuplicateCheckRequest request
    ) {
        UserPrincipal principal = extractPrincipal(authentication);
        log.info("Evaluating candidate #{} for duplicates (principal: {})", candidateId, principal != null ? principal.getId() : null);
        Long companyId = request != null ? request.getCompanyId() : null;
        String correlationId = request != null ? request.getCorrelationId() : null;

        DuplicateDetectionSummaryDto summary = duplicateDetectionService.evaluateCandidateDuplicates(
                principal, candidateId, companyId, correlationId);

        return ResponseEntity.ok(ApiResponse.success("Candidate duplicate evaluation completed successfully", summary));
    }

    @GetMapping({"/api/v1/candidates/{candidateId}/duplicate-checks", "/api/candidates/{candidateId}/duplicate-checks"})
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<PageResponse<DuplicateDetectionCaseDto>>> getCandidateDuplicateResults(
            Authentication authentication,
            @PathVariable Long candidateId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size
    ) {
        UserPrincipal principal = extractPrincipal(authentication);
        log.info("Fetching duplicate cases for candidate #{}", candidateId);
        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        Page<DuplicateDetectionCaseDto> resultPage = duplicateDetectionService.getCandidateDuplicateResults(
                principal, candidateId, pageable);

        return ResponseEntity.ok(ApiResponse.success(
                "Candidate duplicate cases retrieved successfully",
                PageResponse.of(resultPage)
        ));
    }

    // =========================================================================
    // 2. APPLICATION DUPLICATE EVALUATION
    // =========================================================================

    @PostMapping({"/api/v1/applications/duplicate-checks", "/api/applications/duplicate-checks"})
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<DuplicateDetectionSummaryDto>> evaluateApplicationDuplicates(
            Authentication authentication,
            @Valid @RequestBody ApplicationDuplicateCheckRequest request
    ) {
        UserPrincipal principal = extractPrincipal(authentication);
        log.info("Evaluating application duplicate for candidate #{} on job #{}", request.getCandidateId(), request.getJobId());
        DuplicateDetectionSummaryDto summary = duplicateDetectionService.evaluateApplicationDuplicates(principal, request);
        return ResponseEntity.ok(ApiResponse.success("Application duplicate check completed successfully", summary));
    }

    // =========================================================================
    // 3. RESUME DUPLICATE EVALUATION
    // =========================================================================

    @PostMapping({"/api/v1/resumes/{resumeId}/duplicate-checks", "/api/resumes/{resumeId}/duplicate-checks"})
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<DuplicateDetectionSummaryDto>> evaluateResumeDuplicates(
            Authentication authentication,
            @PathVariable Long resumeId,
            @RequestBody(required = false) ResumeDuplicateCheckRequest request
    ) {
        UserPrincipal principal = extractPrincipal(authentication);
        log.info("Evaluating resume #{} for duplicate content", resumeId);
        Long companyId = request != null ? request.getCompanyId() : null;
        String correlationId = request != null ? request.getCorrelationId() : null;

        DuplicateDetectionSummaryDto summary = duplicateDetectionService.evaluateResumeDuplicates(
                principal, resumeId, companyId, correlationId);

        return ResponseEntity.ok(ApiResponse.success("Resume duplicate evaluation completed successfully", summary));
    }

    // =========================================================================
    // 4. FINDING DETAILS
    // =========================================================================

    @GetMapping({"/api/v1/duplicate-findings/{findingId}", "/api/duplicate-findings/{findingId}"})
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<DuplicateFindingDto>> getDuplicateFindingDetails(
            Authentication authentication,
            @PathVariable Long findingId
    ) {
        UserPrincipal principal = extractPrincipal(authentication);
        log.info("Retrieving duplicate finding #{}", findingId);
        DuplicateFindingDto finding = duplicateDetectionService.getDuplicateFindingDetails(principal, findingId);
        return ResponseEntity.ok(ApiResponse.success("Duplicate finding details retrieved successfully", finding));
    }

    // =========================================================================
    // 5. RECRUITER COMPANY OVERVIEW
    // =========================================================================

    @GetMapping({"/api/v1/companies/{companyId}/duplicate-detections", "/api/companies/{companyId}/duplicate-detections"})
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'RECRUITER')")
    public ResponseEntity<ApiResponse<CompanyDuplicateOverviewDto>> getCompanyDuplicateOverview(
            Authentication authentication,
            @PathVariable Long companyId,
            @RequestParam(required = false) DuplicateReviewStatus status,
            @RequestParam(required = false) DuplicateMatchCategory category,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "15") int size
    ) {
        UserPrincipal principal = extractPrincipal(authentication);
        log.info("Retrieving duplicate detection overview for company #{}", companyId);
        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        CompanyDuplicateOverviewDto overview = duplicateDetectionService.getCompanyDuplicateOverview(
                principal, companyId, status, category, pageable);

        return ResponseEntity.ok(ApiResponse.success("Company duplicate overview retrieved successfully", overview));
    }

    // =========================================================================
    // 6. REFERRAL DUPLICATE EVALUATION (Module 21 referral integration)
    // =========================================================================

    @PostMapping({"/api/v1/referrals/{referralId}/duplicate-checks", "/api/referrals/{referralId}/duplicate-checks"})
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'RECRUITER')")
    public ResponseEntity<ApiResponse<DuplicateDetectionSummaryDto>> evaluateReferralDuplicates(
            Authentication authentication,
            @PathVariable Long referralId,
            @RequestParam(required = false) Long companyId
    ) {
        log.info("Evaluating duplicate signals for referral #{}", referralId);
        DuplicateDetectionSummaryDto summary = duplicateDetectionService.evaluateReferralDuplicateSignals(referralId, companyId);
        return ResponseEntity.ok(ApiResponse.success("Referral duplicate evaluation completed successfully", summary));
    }

    @GetMapping({"/api/v1/referrals/{referralId}/duplicate-checks", "/api/referrals/{referralId}/duplicate-checks"})
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'RECRUITER')")
    public ResponseEntity<ApiResponse<DuplicateDetectionSummaryDto>> getReferralDuplicates(
            Authentication authentication,
            @PathVariable Long referralId,
            @RequestParam(required = false) Long companyId
    ) {
        log.info("Fetching duplicate signals for referral #{}", referralId);
        DuplicateDetectionSummaryDto summary = duplicateDetectionService.evaluateReferralDuplicateSignals(referralId, companyId);
        return ResponseEntity.ok(ApiResponse.success("Referral duplicate signals retrieved successfully", summary));
    }
}
