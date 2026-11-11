package com.hyrrapp.modules.referral.interviewreward.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.referral.interviewreward.dto.InterviewRewardEligibilityDto;
import com.hyrrapp.modules.referral.interviewreward.dto.ResolveInterviewRewardRequest;
import com.hyrrapp.modules.referral.interviewreward.service.InterviewMicroRewardEligibilityService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

/**
 * Administrative controller for Module 33: Interview Scheduling Events & Conditional Micro-Reward Eligibility.
 * Provides endpoints for reviewing and resolving pending interview reward cases.
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/admin/referral/interview-rewards")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
public class ReferralInterviewRewardAdminController {

    private final InterviewMicroRewardEligibilityService eligibilityService;

    @GetMapping("/pending-review")
    public ResponseEntity<ApiResponse<Page<InterviewRewardEligibilityDto>>> listPendingReview(
            @RequestParam(required = false) Long companyId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        log.info("Admin {} requesting pending interview reward reviews for company: {}, page: {}, size: {}",
                principal != null ? principal.getId() : "system", companyId, page, size);
        Page<InterviewRewardEligibilityDto> result = eligibilityService.listPendingReview(
                companyId,
                PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt")),
                principal
        );
        return ResponseEntity.ok(ApiResponse.success(result));
    }

    @PostMapping("/{eligibilityId}/resolve")
    public ResponseEntity<ApiResponse<InterviewRewardEligibilityDto>> resolvePendingEligibility(
            @PathVariable Long eligibilityId,
            @Valid @RequestBody ResolveInterviewRewardRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        log.info("Admin {} resolving pending interview reward eligibility ID {}: decision={}, notes={}",
                principal != null ? principal.getId() : "system", eligibilityId, request.getDecision(), request.getResolutionNotes());
        InterviewRewardEligibilityDto result = eligibilityService.resolvePendingEligibility(eligibilityId, request, principal);
        return ResponseEntity.ok(ApiResponse.success(result));
    }
}

