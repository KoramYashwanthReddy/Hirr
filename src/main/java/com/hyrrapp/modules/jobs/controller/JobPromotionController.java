package com.hyrrapp.modules.jobs.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.jobs.dto.JobPromotionEligibilityDto;
import com.hyrrapp.modules.jobs.dto.JobPromotionRequest;
import com.hyrrapp.modules.jobs.dto.JobPromotionResponse;
import com.hyrrapp.modules.jobs.security.JobAuthorizationService;
import com.hyrrapp.modules.jobs.service.JobPromotionService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * Unified Canonical Job Promotion REST Controller (Module 18).
 * Handles promotion eligibility checks, promotion creation/activation/scheduling,
 * cancellations, and metrics for individual posters and company hiring teams.
 */
@Slf4j
@RestController
@RequestMapping({"/api/v1/jobs/manage/{jobId}/promotions", "/api/jobs/manage/{jobId}/promotions"})
@RequiredArgsConstructor
public class JobPromotionController {

    private final JobPromotionService jobPromotionService;

    @Autowired(required = false)
    private JobAuthorizationService jobAuthorizationService;

    public void setJobAuthorizationService(JobAuthorizationService jobAuthorizationService) {
        this.jobAuthorizationService = jobAuthorizationService;
    }

    @Autowired(required = false)
    private com.hyrrapp.modules.superadmin.repository.JobPostingRepository jobPostingRepository;

    public void setJobPostingRepository(com.hyrrapp.modules.superadmin.repository.JobPostingRepository jobPostingRepository) {
        this.jobPostingRepository = jobPostingRepository;
    }

    /**
     * Advisory eligibility preflight check before user promotes a job.
     */
    @GetMapping("/eligibility")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<JobPromotionEligibilityDto>> checkEligibility(
            @PathVariable("jobId") Long jobId,
            @RequestParam(value = "companyId", required = false) Long companyId,
            @AuthenticationPrincipal UserPrincipal principal) {

        String actor = principal != null ? principal.getUsername() : "USER";
        Long userId = principal != null ? principal.getId() : null;

        if (jobAuthorizationService != null && jobPostingRepository != null) {
            jobPostingRepository.findById(jobId).ifPresent(j -> jobAuthorizationService.checkCanPromoteJob(j, principal));
        }

        JobPromotionEligibilityDto dto = jobPromotionService.checkEligibility(jobId, userId, companyId, actor);
        return ResponseEntity.ok(ApiResponse.success(dto));
    }

    /**
     * Atomically creates and activates or schedules a job promotion.
     */
    @PostMapping
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<JobPromotionResponse>> activatePromotion(
            @PathVariable("jobId") Long jobId,
            @RequestParam(value = "companyId", required = false) Long companyId,
            @Valid @RequestBody JobPromotionRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {

        String actor = principal != null ? principal.getUsername() : "USER";
        Long userId = principal != null ? principal.getId() : null;

        if (jobAuthorizationService != null && jobPostingRepository != null) {
            jobPostingRepository.findById(jobId).ifPresent(j -> jobAuthorizationService.checkCanPromoteJob(j, principal));
        }

        JobPromotionResponse response = jobPromotionService.activatePromotion(jobId, request, userId, companyId, actor);
        return ResponseEntity.ok(ApiResponse.success("Job promotion initiated successfully", response));
    }

    /**
     * Lists all promotion history for a job.
     */
    @GetMapping
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<List<JobPromotionResponse>>> listPromotions(
            @PathVariable("jobId") Long jobId,
            @RequestParam(value = "companyId", required = false) Long companyId,
            @AuthenticationPrincipal UserPrincipal principal) {

        String actor = principal != null ? principal.getUsername() : "USER";
        Long userId = principal != null ? principal.getId() : null;

        List<JobPromotionResponse> list = jobPromotionService.getJobPromotions(jobId, actor, userId, companyId);
        return ResponseEntity.ok(ApiResponse.success(list));
    }

    /**
     * Gets a specific promotion record by ID.
     */
    @GetMapping("/{promotionId}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<JobPromotionResponse>> getPromotion(
            @PathVariable("jobId") Long jobId,
            @PathVariable("promotionId") Long promotionId,
            @RequestParam(value = "companyId", required = false) Long companyId,
            @AuthenticationPrincipal UserPrincipal principal) {

        String actor = principal != null ? principal.getUsername() : "USER";
        Long userId = principal != null ? principal.getId() : null;

        JobPromotionResponse response = jobPromotionService.getPromotion(jobId, promotionId, actor, userId, companyId);
        return ResponseEntity.ok(ApiResponse.success(response));
    }

    /**
     * Cancels an active or scheduled promotion.
     */
    @PostMapping("/{promotionId}/cancel")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<JobPromotionResponse>> cancelPromotion(
            @PathVariable("jobId") Long jobId,
            @PathVariable("promotionId") Long promotionId,
            @RequestBody(required = false) Map<String, String> body,
            @RequestParam(value = "companyId", required = false) Long companyId,
            @AuthenticationPrincipal UserPrincipal principal) {

        String actor = principal != null ? principal.getUsername() : "USER";
        Long userId = principal != null ? principal.getId() : null;
        String reason = body != null ? body.get("reason") : "Cancelled by user";

        JobPromotionResponse response = jobPromotionService.cancelPromotion(jobId, promotionId, reason, actor, userId, companyId);
        return ResponseEntity.ok(ApiResponse.success("Job promotion cancelled successfully", response));
    }

    /**
     * Public / Candidate engagement tracking: records impression on a promoted job listing.
     */
    @PostMapping("/{promotionId}/impression")
    public ResponseEntity<ApiResponse<Void>> recordImpression(
            @PathVariable("jobId") Long jobId,
            @PathVariable("promotionId") Long promotionId) {

        jobPromotionService.recordImpression(promotionId);
        return ResponseEntity.ok(ApiResponse.success("Impression recorded", null));
    }

    /**
     * Public / Candidate engagement tracking: records click on a promoted job listing.
     */
    @PostMapping("/{promotionId}/click")
    public ResponseEntity<ApiResponse<Void>> recordClick(
            @PathVariable("jobId") Long jobId,
            @PathVariable("promotionId") Long promotionId) {

        jobPromotionService.recordClick(promotionId);
        return ResponseEntity.ok(ApiResponse.success("Click recorded", null));
    }
}
