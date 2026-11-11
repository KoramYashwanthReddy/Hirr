package com.hyrrapp.modules.referral.consent.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.referral.consent.dto.*;
import com.hyrrapp.modules.referral.consent.service.EmploymentVerificationEvidenceService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * REST controller for candidate & recruiter verification evidence submission, review, and compliance checking.
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/referral/evidence")
@RequiredArgsConstructor
public class ReferralVerificationEvidenceController {

    private final EmploymentVerificationEvidenceService evidenceService;

    @PostMapping("/submit")
    @PreAuthorize("hasAnyRole('USER', 'CANDIDATE', 'RECRUITER', 'COMPANY_ADMIN', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<VerificationEvidenceDto>> submitEvidence(
            @Valid @RequestBody SubmitEvidenceRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        log.info("User {} submitting evidence for application {}", principal != null ? principal.getId() : "anonymous", request.getJobApplicationId());
        VerificationEvidenceDto result = evidenceService.submitEvidence(request, principal);
        return ResponseEntity.ok(ApiResponse.success(result));
    }

    @PostMapping("/{evidenceId}/review")
    @PreAuthorize("hasAnyRole('RECRUITER', 'COMPANY_ADMIN', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<VerificationEvidenceDto>> reviewEvidence(
            @PathVariable Long evidenceId,
            @Valid @RequestBody ReviewEvidenceRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        log.info("User {} reviewing evidence {}", principal != null ? principal.getId() : "anonymous", evidenceId);
        VerificationEvidenceDto result = evidenceService.reviewEvidence(evidenceId, request, principal);
        return ResponseEntity.ok(ApiResponse.success(result));
    }

    @GetMapping("/{evidenceId}")
    @PreAuthorize("hasAnyRole('USER', 'CANDIDATE', 'RECRUITER', 'COMPANY_ADMIN', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<VerificationEvidenceDto>> getEvidence(
            @PathVariable Long evidenceId,
            @RequestParam(required = false, defaultValue = "Inspection") String reason,
            HttpServletRequest servletRequest,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        String clientIp = extractClientIp(servletRequest);
        String userAgent = servletRequest.getHeader("User-Agent");
        VerificationEvidenceDto result = evidenceService.getEvidenceById(evidenceId, reason, clientIp, userAgent, principal);
        return ResponseEntity.ok(ApiResponse.success(result));
    }

    @GetMapping("/application/{applicationId}")
    @PreAuthorize("hasAnyRole('USER', 'CANDIDATE', 'RECRUITER', 'COMPANY_ADMIN', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<List<VerificationEvidenceDto>>> getEvidenceForApplication(
            @PathVariable Long applicationId,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        List<VerificationEvidenceDto> result = evidenceService.getEvidenceForApplication(applicationId, principal);
        return ResponseEntity.ok(ApiResponse.success(result));
    }

    @GetMapping("/application/{applicationId}/compliance-summary")
    @PreAuthorize("hasAnyRole('USER', 'CANDIDATE', 'RECRUITER', 'COMPANY_ADMIN', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<ConsentVerificationComplianceSummaryDto>> getComplianceSummary(
            @PathVariable Long applicationId,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        ConsentVerificationComplianceSummaryDto result = evidenceService.getComplianceSummary(applicationId, principal);
        return ResponseEntity.ok(ApiResponse.success(result));
    }

    private String extractClientIp(HttpServletRequest request) {
        if (request == null) return "unknown";
        String xForwardedFor = request.getHeader("X-Forwarded-For");
        if (xForwardedFor != null && !xForwardedFor.trim().isEmpty()) {
            return xForwardedFor.split(",")[0].trim();
        }
        return request.getRemoteAddr() != null ? request.getRemoteAddr() : "unknown";
    }
}

