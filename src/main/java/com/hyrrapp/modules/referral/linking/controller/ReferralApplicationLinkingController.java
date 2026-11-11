package com.hyrrapp.modules.referral.linking.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.referral.linking.dto.ApplicationAttributionSummaryDto;
import com.hyrrapp.modules.referral.linking.dto.LinkReferralApplicationRequest;
import com.hyrrapp.modules.referral.linking.dto.LinkageValidationResultDto;
import com.hyrrapp.modules.referral.linking.dto.ReferralApplicationLinkageDto;
import com.hyrrapp.modules.referral.linking.service.ReferralApplicationLinkingService;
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
@RequestMapping("/api/v1/referral/application-linking")
@RequiredArgsConstructor
@PreAuthorize("isAuthenticated()")
public class ReferralApplicationLinkingController {

    private final ReferralApplicationLinkingService linkingService;

    /**
     * Validates proposed referral-to-application link against candidate, job, company, and eligibility invariants.
     */
    @PostMapping("/validate")
    public ResponseEntity<ApiResponse<LinkageValidationResultDto>> validateLinkage(
            @RequestParam Long referralSubmissionId,
            @RequestParam Long jobApplicationId,
            @AuthenticationPrincipal UserPrincipal principal) {
        log.info("User {} validating linkage [submissionId={}, applicationId={}]",
                principal != null ? principal.getId() : null, referralSubmissionId, jobApplicationId);
        LinkageValidationResultDto result = linkingService.validateLinkage(referralSubmissionId, jobApplicationId, principal);
        return ResponseEntity.ok(ApiResponse.success("Linkage validation completed", result));
    }

    /**
     * Explicitly links a referral submission to a recruitment job application.
     */
    @PostMapping("/link")
    public ResponseEntity<ApiResponse<ReferralApplicationLinkageDto>> linkReferralToApplication(
            @Valid @RequestBody LinkReferralApplicationRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        log.info("User {} creating referral application linkage [submissionId={}, applicationId={}]",
                principal != null ? principal.getId() : null, request.getReferralSubmissionId(), request.getJobApplicationId());
        ReferralApplicationLinkageDto dto = linkingService.linkReferralToApplication(request, principal);
        return ResponseEntity.ok(ApiResponse.success("Referral authoritatively linked to job application", dto));
    }

    /**
     * Retrieves referral attribution and linkage details for a job application.
     */
    @GetMapping("/applications/{applicationId}")
    public ResponseEntity<ApiResponse<ApplicationAttributionSummaryDto>> getApplicationAttribution(
            @PathVariable Long applicationId,
            @AuthenticationPrincipal UserPrincipal principal) {
        log.info("User {} fetching attribution summary for application ID {}",
                principal != null ? principal.getId() : null, applicationId);
        ApplicationAttributionSummaryDto summary = linkingService.getApplicationAttribution(applicationId, principal);
        return ResponseEntity.ok(ApiResponse.success("Application attribution retrieved successfully", summary));
    }

    /**
     * Retrieves all recruitment applications linked to a referral submission.
     */
    @GetMapping("/submissions/{submissionId}")
    public ResponseEntity<ApiResponse<List<ReferralApplicationLinkageDto>>> getReferralApplications(
            @PathVariable Long submissionId,
            @AuthenticationPrincipal UserPrincipal principal) {
        log.info("User {} fetching linked applications for referral submission ID {}",
                principal != null ? principal.getId() : null, submissionId);
        List<ReferralApplicationLinkageDto> applications = linkingService.getReferralApplications(submissionId, principal);
        return ResponseEntity.ok(ApiResponse.success("Referral applications retrieved successfully", applications));
    }

    /**
     * Retrieves a linkage record snapshot by its unique linkage reference.
     */
    @GetMapping("/validations/{linkageReference}")
    public ResponseEntity<ApiResponse<ReferralApplicationLinkageDto>> getLinkageByReference(
            @PathVariable String linkageReference,
            @AuthenticationPrincipal UserPrincipal principal) {
        log.info("User {} fetching linkage record by reference {}",
                principal != null ? principal.getId() : null, linkageReference);
        ReferralApplicationLinkageDto linkage = linkingService.getLinkageByReference(linkageReference, principal);
        return ResponseEntity.ok(ApiResponse.success("Linkage record retrieved successfully", linkage));
    }
}

