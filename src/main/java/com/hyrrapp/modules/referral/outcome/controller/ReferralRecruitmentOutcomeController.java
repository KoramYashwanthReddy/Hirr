package com.hyrrapp.modules.referral.outcome.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.referral.outcome.dto.*;
import com.hyrrapp.modules.referral.outcome.service.RecruitmentOutcomeManagementService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * REST controller for Module 35: Candidate Rejection, Withdrawal, Cancellation & Early Termination Handling.
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/referral/outcomes")
@RequiredArgsConstructor
public class ReferralRecruitmentOutcomeController {

    private final RecruitmentOutcomeManagementService outcomeManagementService;

    @PostMapping("/application/{applicationId}/reject")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'RECRUITER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<RecruitmentOutcomeDto>> rejectApplication(
            @PathVariable Long applicationId,
            @Valid @RequestBody RejectApplicationOutcomeRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        log.info("User {} rejecting application {}", principal != null ? principal.getId() : "anonymous", applicationId);
        RecruitmentOutcomeDto result = outcomeManagementService.rejectApplication(applicationId, request, principal);
        return ResponseEntity.ok(ApiResponse.success(result));
    }

    @PostMapping("/application/{applicationId}/withdraw")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'RECRUITER', 'COMPANY_ADMIN', 'CANDIDATE', 'USER')")
    public ResponseEntity<ApiResponse<RecruitmentOutcomeDto>> withdrawApplication(
            @PathVariable Long applicationId,
            @Valid @RequestBody(required = false) WithdrawApplicationOutcomeRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        log.info("User {} withdrawing application {}", principal != null ? principal.getId() : "anonymous", applicationId);
        RecruitmentOutcomeDto result = outcomeManagementService.withdrawApplication(applicationId, request, principal);
        return ResponseEntity.ok(ApiResponse.success(result));
    }

    @PostMapping("/application/{applicationId}/interview/cancel")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'RECRUITER', 'COMPANY_ADMIN', 'CANDIDATE', 'USER')")
    public ResponseEntity<ApiResponse<RecruitmentOutcomeDto>> cancelInterview(
            @PathVariable Long applicationId,
            @Valid @RequestBody CancelInterviewOutcomeRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        log.info("User {} cancelling interview for application {}", principal != null ? principal.getId() : "anonymous", applicationId);
        RecruitmentOutcomeDto result = outcomeManagementService.cancelInterview(applicationId, request, principal);
        return ResponseEntity.ok(ApiResponse.success(result));
    }

    @PostMapping("/application/{applicationId}/interview/no-show")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'RECRUITER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<RecruitmentOutcomeDto>> recordInterviewNoShow(
            @PathVariable Long applicationId,
            @Valid @RequestBody RecordInterviewNoShowRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        log.info("User {} recording interview no-show for application {}", principal != null ? principal.getId() : "anonymous", applicationId);
        RecruitmentOutcomeDto result = outcomeManagementService.recordInterviewNoShow(applicationId, request, principal);
        return ResponseEntity.ok(ApiResponse.success(result));
    }

    @PostMapping("/application/{applicationId}/offer/withdraw")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'RECRUITER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<RecruitmentOutcomeDto>> withdrawOffer(
            @PathVariable Long applicationId,
            @Valid @RequestBody WithdrawOfferOutcomeRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        log.info("User {} withdrawing offer for application {}", principal != null ? principal.getId() : "anonymous", applicationId);
        RecruitmentOutcomeDto result = outcomeManagementService.withdrawOffer(applicationId, request, principal);
        return ResponseEntity.ok(ApiResponse.success(result));
    }

    @PostMapping("/job/{jobId}/cancel")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'RECRUITER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<List<RecruitmentOutcomeDto>>> cancelRecruitmentJob(
            @PathVariable Long jobId,
            @Valid @RequestBody CancelRecruitmentJobRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        log.info("User {} cancelling job recruitment for jobId {}", principal != null ? principal.getId() : "anonymous", jobId);
        List<RecruitmentOutcomeDto> result = outcomeManagementService.cancelRecruitmentJob(jobId, request, principal);
        return ResponseEntity.ok(ApiResponse.success(result));
    }

    @PostMapping("/early-termination")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<EarlyTerminationDto>> recordEarlyTermination(
            @Valid @RequestBody RecordEarlyTerminationRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        log.info("User {} recording early termination for joining {}", principal != null ? principal.getId() : "anonymous",
                request != null ? request.getJoiningConfirmationId() : "null");
        EarlyTerminationDto result = outcomeManagementService.recordEarlyTermination(request, principal);
        return ResponseEntity.ok(ApiResponse.success(result));
    }

    @GetMapping("/application/{applicationId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'RECRUITER', 'COMPANY_ADMIN', 'CANDIDATE', 'USER')")
    public ResponseEntity<ApiResponse<List<RecruitmentOutcomeDto>>> getOutcomesByApplicationId(
            @PathVariable Long applicationId,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        List<RecruitmentOutcomeDto> result = outcomeManagementService.getOutcomesByApplicationId(applicationId, principal);
        return ResponseEntity.ok(ApiResponse.success(result));
    }

    @GetMapping("/submission/{referralSubmissionId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'RECRUITER', 'COMPANY_ADMIN', 'USER')")
    public ResponseEntity<ApiResponse<List<RecruitmentOutcomeDto>>> getOutcomesBySubmissionId(
            @PathVariable Long referralSubmissionId,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        List<RecruitmentOutcomeDto> result = outcomeManagementService.getOutcomesBySubmissionId(referralSubmissionId, principal);
        return ResponseEntity.ok(ApiResponse.success(result));
    }

    @GetMapping("/{outcomeId}/explanation")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'RECRUITER', 'COMPANY_ADMIN', 'USER')")
    public ResponseEntity<ApiResponse<ReferralOutcomePolicyExplanationDto>> getPolicyExplanation(
            @PathVariable Long outcomeId,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        ReferralOutcomePolicyExplanationDto result = outcomeManagementService.getPolicyExplanation(outcomeId, principal);
        return ResponseEntity.ok(ApiResponse.success(result));
    }
}

