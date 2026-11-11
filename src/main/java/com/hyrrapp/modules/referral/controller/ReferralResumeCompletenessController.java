package com.hyrrapp.modules.referral.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.referral.completeness.dto.CompletenessRemediationDto;
import com.hyrrapp.modules.referral.completeness.dto.EvaluateCompletenessRequest;
import com.hyrrapp.modules.referral.completeness.dto.ResumeCompletenessValidationDto;
import com.hyrrapp.modules.referral.completeness.model.ValidationTriggerSource;
import com.hyrrapp.modules.referral.completeness.service.ReferralResumeCompletenessService;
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
@RequestMapping("/api/v1/referral/resume-completeness")
@RequiredArgsConstructor
@PreAuthorize("isAuthenticated()")
public class ReferralResumeCompletenessController {

    private final ReferralResumeCompletenessService completenessService;

    /**
     * Evaluates completeness for an arbitrary candidate document or referral submission pre-flight.
     */
    @PostMapping("/evaluate")
    public ResponseEntity<ApiResponse<ResumeCompletenessValidationDto>> evaluateCompleteness(
            @Valid @RequestBody EvaluateCompletenessRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        log.info("User {} evaluating resume completeness [submissionId={}, candidateId={}, docId={}]",
                principal != null ? principal.getId() : null, request.getReferralSubmissionId(), request.getCandidateUserId(), request.getDocumentId());
        ResumeCompletenessValidationDto result = completenessService.evaluateCompleteness(request, principal);
        return ResponseEntity.ok(ApiResponse.success("Resume completeness evaluated successfully", result));
    }

    /**
     * Triggers evaluation or re-evaluation of resume completeness for a specific referral submission.
     */
    @PostMapping("/submissions/{submissionId}/evaluate")
    public ResponseEntity<ApiResponse<ResumeCompletenessValidationDto>> evaluateSubmissionCompleteness(
            @PathVariable Long submissionId,
            @RequestParam(defaultValue = "CANDIDATE_RECHECK") ValidationTriggerSource triggerSource,
            @AuthenticationPrincipal UserPrincipal principal) {
        log.info("User {} triggering completeness evaluation for submission ID {} (trigger={})",
                principal != null ? principal.getId() : null, submissionId, triggerSource);
        ResumeCompletenessValidationDto result = completenessService.evaluateSubmissionCompleteness(submissionId, triggerSource, principal);
        return ResponseEntity.ok(ApiResponse.success("Submission resume completeness evaluated successfully", result));
    }

    /**
     * Retrieves the current active completeness validation result for a referral submission.
     */
    @GetMapping("/submissions/{submissionId}/current")
    public ResponseEntity<ApiResponse<ResumeCompletenessValidationDto>> getCurrentValidation(
            @PathVariable Long submissionId,
            @AuthenticationPrincipal UserPrincipal principal) {
        log.info("User {} fetching current completeness validation for submission ID {}",
                principal != null ? principal.getId() : null, submissionId);
        ResumeCompletenessValidationDto result = completenessService.getCurrentValidation(submissionId, principal);
        return ResponseEntity.ok(ApiResponse.success("Current resume completeness retrieved successfully", result));
    }

    /**
     * Retrieves historical completeness validation evaluations for a referral submission.
     */
    @GetMapping("/submissions/{submissionId}/history")
    public ResponseEntity<ApiResponse<List<ResumeCompletenessValidationDto>>> getValidationHistory(
            @PathVariable Long submissionId,
            @AuthenticationPrincipal UserPrincipal principal) {
        log.info("User {} fetching completeness validation history for submission ID {}",
                principal != null ? principal.getId() : null, submissionId);
        List<ResumeCompletenessValidationDto> history = completenessService.getValidationHistory(submissionId, principal);
        return ResponseEntity.ok(ApiResponse.success("Validation history retrieved successfully", history));
    }

    /**
     * Retrieves structured remediation guidance for candidate and referrer (missing fields, warnings, canSubmit flag).
     */
    @GetMapping("/submissions/{submissionId}/remediation")
    public ResponseEntity<ApiResponse<CompletenessRemediationDto>> getRemediationGuidance(
            @PathVariable Long submissionId,
            @AuthenticationPrincipal UserPrincipal principal) {
        log.info("User {} fetching completeness remediation for submission ID {}",
                principal != null ? principal.getId() : null, submissionId);
        CompletenessRemediationDto guidance = completenessService.getRemediationGuidance(submissionId, principal);
        return ResponseEntity.ok(ApiResponse.success("Remediation guidance retrieved successfully", guidance));
    }

    /**
     * Retrieves a specific validation record by its immutable validation reference.
     */
    @GetMapping("/validations/{reference}")
    public ResponseEntity<ApiResponse<ResumeCompletenessValidationDto>> getValidationByReference(
            @PathVariable String reference,
            @AuthenticationPrincipal UserPrincipal principal) {
        log.info("User {} fetching validation record by reference {}",
                principal != null ? principal.getId() : null, reference);
        ResumeCompletenessValidationDto result = completenessService.getValidationByReference(reference, principal);
        return ResponseEntity.ok(ApiResponse.success("Validation record retrieved successfully", result));
    }
}

