package com.hyrrapp.modules.referral.hiring.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.referral.hiring.dto.*;
import com.hyrrapp.modules.referral.hiring.service.HiringOutcomeVerificationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * REST controller for Module 34: Verified Hiring, Offer Acceptance & Joining Confirmation.
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/referral/hiring")
@RequiredArgsConstructor
public class ReferralHiringVerificationController {

    private final HiringOutcomeVerificationService hiringVerificationService;

    @PostMapping("/application/{applicationId}/verify")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'RECRUITER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<HiringVerificationDto>> verifyHiringOutcome(
            @PathVariable Long applicationId,
            @Valid @RequestBody(required = false) VerifyHiringRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        log.info("User {} verifying hiring outcome for application {}",
                principal != null ? principal.getId() : "anonymous", applicationId);
        HiringVerificationDto result = hiringVerificationService.verifyHiringOutcome(applicationId, request, principal);
        return ResponseEntity.ok(ApiResponse.success(result));
    }

    @PostMapping("/application/{applicationId}/confirm-joining")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'RECRUITER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<JoiningConfirmationDto>> confirmJoining(
            @PathVariable Long applicationId,
            @Valid @RequestBody ConfirmJoiningRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        log.info("User {} confirming joining for application {}",
                principal != null ? principal.getId() : "anonymous", applicationId);
        JoiningConfirmationDto result = hiringVerificationService.confirmJoining(applicationId, request, principal);
        return ResponseEntity.ok(ApiResponse.success(result));
    }

    @PostMapping("/joining/{confirmationId}/revoke")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'RECRUITER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<JoiningConfirmationDto>> revokeJoiningConfirmation(
            @PathVariable Long confirmationId,
            @Valid @RequestBody RevokeJoiningRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        log.info("User {} revoking joining confirmation {}",
                principal != null ? principal.getId() : "anonymous", confirmationId);
        JoiningConfirmationDto result = hiringVerificationService.revokeJoiningConfirmation(confirmationId, request, principal);
        return ResponseEntity.ok(ApiResponse.success(result));
    }

    @GetMapping("/application/{applicationId}/verification")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<HiringVerificationDto>> getVerificationByApplication(
            @PathVariable Long applicationId,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        HiringVerificationDto result = hiringVerificationService.getVerificationByApplicationId(applicationId, principal);
        return ResponseEntity.ok(ApiResponse.success(result));
    }

    @GetMapping("/application/{applicationId}/joining")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<JoiningConfirmationDto>> getJoiningByApplication(
            @PathVariable Long applicationId,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        JoiningConfirmationDto result = hiringVerificationService.getJoiningConfirmationByApplicationId(applicationId, principal);
        return ResponseEntity.ok(ApiResponse.success(result));
    }

    @GetMapping("/application/{applicationId}/rewards")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<List<HiringRewardEligibilityDto>>> getRewardsByApplication(
            @PathVariable Long applicationId,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        List<HiringRewardEligibilityDto> result = hiringVerificationService.getRewardEligibilitiesByApplicationId(applicationId, principal);
        return ResponseEntity.ok(ApiResponse.success(result));
    }

    @GetMapping("/submission/{referralSubmissionId}/rewards")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<List<HiringRewardEligibilityDto>>> getRewardsBySubmission(
            @PathVariable Long referralSubmissionId,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        List<HiringRewardEligibilityDto> result = hiringVerificationService.getRewardEligibilitiesBySubmissionId(referralSubmissionId, principal);
        return ResponseEntity.ok(ApiResponse.success(result));
    }

    @GetMapping("/reward/{eligibilityId}/explanation")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<HiringDecisionExplanationDto>> getDecisionExplanation(
            @PathVariable Long eligibilityId,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        HiringDecisionExplanationDto result = hiringVerificationService.getHiringDecisionExplanation(eligibilityId, principal);
        return ResponseEntity.ok(ApiResponse.success(result));
    }
}

