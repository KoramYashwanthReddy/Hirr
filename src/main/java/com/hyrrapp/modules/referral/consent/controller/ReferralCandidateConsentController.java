package com.hyrrapp.modules.referral.consent.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.referral.consent.dto.*;
import com.hyrrapp.modules.referral.consent.service.CandidateConsentService;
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
 * REST controller for candidate consent capture, lifecycle management, and referral disclosure acknowledgment.
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/referral/consent")
@RequiredArgsConstructor
public class ReferralCandidateConsentController {

    private final CandidateConsentService consentService;

    @PostMapping("/capture")
    @PreAuthorize("hasAnyRole('USER', 'CANDIDATE', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<CandidateConsentDto>> captureConsent(
            @Valid @RequestBody CaptureConsentRequest request,
            HttpServletRequest servletRequest,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        String clientIp = extractClientIp(servletRequest);
        String userAgent = servletRequest.getHeader("User-Agent");
        CandidateConsentDto result = consentService.captureConsent(request, clientIp, userAgent, principal);
        return ResponseEntity.ok(ApiResponse.success(result));
    }

    @PostMapping("/{consentId}/withdraw")
    @PreAuthorize("hasAnyRole('USER', 'CANDIDATE', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<CandidateConsentDto>> withdrawConsent(
            @PathVariable Long consentId,
            @RequestBody(required = false) WithdrawConsentRequest request,
            HttpServletRequest servletRequest,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        String clientIp = extractClientIp(servletRequest);
        String userAgent = servletRequest.getHeader("User-Agent");
        CandidateConsentDto result = consentService.withdrawConsent(consentId, request, clientIp, userAgent, principal);
        return ResponseEntity.ok(ApiResponse.success(result));
    }

    @GetMapping("/{consentId}")
    @PreAuthorize("hasAnyRole('USER', 'CANDIDATE', 'RECRUITER', 'COMPANY_ADMIN', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<CandidateConsentDto>> getConsent(
            @PathVariable Long consentId,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        CandidateConsentDto result = consentService.getConsentById(consentId, principal);
        return ResponseEntity.ok(ApiResponse.success(result));
    }

    @GetMapping("/candidate/{candidateUserId}")
    @PreAuthorize("hasAnyRole('USER', 'CANDIDATE', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<List<CandidateConsentDto>>> getConsentsForCandidate(
            @PathVariable Long candidateUserId,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        List<CandidateConsentDto> result = consentService.getConsentsForCandidate(candidateUserId, principal);
        return ResponseEntity.ok(ApiResponse.success(result));
    }

    @GetMapping("/application/{applicationId}")
    @PreAuthorize("hasAnyRole('USER', 'CANDIDATE', 'RECRUITER', 'COMPANY_ADMIN', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<List<CandidateConsentDto>>> getConsentsForApplication(
            @PathVariable Long applicationId,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        List<CandidateConsentDto> result = consentService.getConsentsForApplication(applicationId, principal);
        return ResponseEntity.ok(ApiResponse.success(result));
    }

    @PostMapping("/disclosure/acknowledge")
    @PreAuthorize("hasAnyRole('USER', 'CANDIDATE', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<ReferralDisclosureDto>> acknowledgeDisclosure(
            @Valid @RequestBody AcknowledgeDisclosureRequest request,
            HttpServletRequest servletRequest,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        String clientIp = extractClientIp(servletRequest);
        String userAgent = servletRequest.getHeader("User-Agent");
        ReferralDisclosureDto result = consentService.acknowledgeReferralDisclosure(request, clientIp, userAgent, principal);
        return ResponseEntity.ok(ApiResponse.success(result));
    }

    @GetMapping("/disclosure/application/{applicationId}")
    @PreAuthorize("hasAnyRole('USER', 'CANDIDATE', 'RECRUITER', 'COMPANY_ADMIN', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<ReferralDisclosureDto>> getDisclosureForApplication(
            @PathVariable Long applicationId,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        ReferralDisclosureDto result = consentService.getDisclosureByApplicationId(applicationId, principal);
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

