package com.hyrrapp.modules.referral.interviewreward.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.referral.interviewreward.dto.InterviewRewardDecisionExplanationDto;
import com.hyrrapp.modules.referral.interviewreward.dto.InterviewRewardEligibilityDto;
import com.hyrrapp.modules.referral.interviewreward.service.InterviewMicroRewardEligibilityService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Controller for Module 33: Interview Scheduling Events & Conditional Micro-Reward Eligibility.
 * Provides endpoints for retrieving, explaining, and re-evaluating referral interview reward eligibility.
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/referral/interview-rewards")
@RequiredArgsConstructor
public class ReferralInterviewRewardController {

    private final InterviewMicroRewardEligibilityService eligibilityService;

    @GetMapping("/interview/{interviewId}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<InterviewRewardEligibilityDto>> getEligibilityForInterview(
            @PathVariable Long interviewId,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        log.info("User {} fetching reward eligibility for interview {}",
                principal != null ? principal.getId() : "anonymous", interviewId);
        InterviewRewardEligibilityDto result = eligibilityService.getEligibilityForInterview(interviewId, principal);
        return ResponseEntity.ok(ApiResponse.success(result));
    }

    @GetMapping("/application/{applicationId}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<List<InterviewRewardEligibilityDto>>> getEligibilitiesForApplication(
            @PathVariable Long applicationId,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        log.info("User {} fetching reward eligibilities for job application {}",
                principal != null ? principal.getId() : "anonymous", applicationId);
        List<InterviewRewardEligibilityDto> result = eligibilityService.getEligibilitiesForApplication(applicationId, principal);
        return ResponseEntity.ok(ApiResponse.success(result));
    }

    @GetMapping("/referral/{referralSubmissionId}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<List<InterviewRewardEligibilityDto>>> getEligibilitiesForReferral(
            @PathVariable Long referralSubmissionId,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        log.info("User {} fetching reward eligibilities for referral submission {}",
                principal != null ? principal.getId() : "anonymous", referralSubmissionId);
        List<InterviewRewardEligibilityDto> result = eligibilityService.getEligibilitiesForReferral(referralSubmissionId, principal);
        return ResponseEntity.ok(ApiResponse.success(result));
    }

    @GetMapping("/{eligibilityId}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<InterviewRewardEligibilityDto>> getEligibilityById(
            @PathVariable Long eligibilityId,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        log.info("User {} fetching interview reward eligibility ID {}",
                principal != null ? principal.getId() : "anonymous", eligibilityId);
        InterviewRewardEligibilityDto result = eligibilityService.getEligibilityById(eligibilityId, principal);
        return ResponseEntity.ok(ApiResponse.success(result));
    }

    @GetMapping("/{eligibilityId}/explanation")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<InterviewRewardDecisionExplanationDto>> getDecisionExplanation(
            @PathVariable Long eligibilityId,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        log.info("User {} requesting decision explanation for interview reward eligibility ID {}",
                principal != null ? principal.getId() : "anonymous", eligibilityId);
        InterviewRewardDecisionExplanationDto result = eligibilityService.getDecisionExplanation(eligibilityId, principal);
        return ResponseEntity.ok(ApiResponse.success(result));
    }

    @PostMapping("/{eligibilityId}/re-evaluate")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'RECRUITER')")
    public ResponseEntity<ApiResponse<InterviewRewardEligibilityDto>> reevaluateEligibility(
            @PathVariable Long eligibilityId,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        log.info("User {} requesting re-evaluation for interview reward eligibility ID {}",
                principal != null ? principal.getId() : "anonymous", eligibilityId);
        InterviewRewardEligibilityDto result = eligibilityService.reevaluateEligibility(eligibilityId, principal);
        return ResponseEntity.ok(ApiResponse.success(result));
    }
}

