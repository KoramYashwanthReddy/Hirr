package com.hyrrapp.modules.referral.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.referral.dto.*;
import com.hyrrapp.modules.referral.model.AttributionStatus;
import com.hyrrapp.modules.referral.service.ReferralAttributionService;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.io.IOException;
import java.net.URI;
import java.util.List;

@Slf4j
@RestController
@RequiredArgsConstructor
public class ReferralAttributionController {

    private final ReferralAttributionService attributionService;

    /**
     * Public vanity entry point for referral links: /r/{token}
     * Resolves token and either redirects visitor to canonical job/campaign application page,
     * or returns JSON resolution payload if requested.
     */
    @GetMapping("/r/{token}")
    public ResponseEntity<?> resolveAndRouteReferralLink(
            @PathVariable String token,
            @RequestHeader(value = "Accept", required = false) String acceptHeader,
            @RequestParam(value = "format", required = false) String format,
            HttpServletResponse response) throws IOException {

        log.info("Public landing request for referral token: {}",
                token != null && token.length() >= 8 ? token.substring(0, 8) + "..." : "unknown");

        PublicReferralTokenResolutionDto resolution = attributionService.resolveLandingToken(token);

        // If JSON requested explicitly by client API or test runner
        if ("json".equalsIgnoreCase(format) || (acceptHeader != null && acceptHeader.contains("application/json") && !acceptHeader.contains("text/html"))) {
            return ResponseEntity.ok(ApiResponse.success("Referral token resolved successfully", resolution));
        }

        // Determine destination redirect URI
        String targetUrl;
        if (resolution.isValid() && resolution.getJobId() != null) {
            targetUrl = "/jobs/" + resolution.getJobId() + "?ref=" + token;
        } else if (resolution.isValid()) {
            targetUrl = "/apply?ref=" + token;
        } else {
            targetUrl = "/jobs?ref_error=" + (resolution.getInvalidReason() != null ? resolution.getInvalidReason().toLowerCase() : "invalid_token");
        }

        return ResponseEntity.status(HttpStatus.FOUND)
                .location(URI.create(targetUrl))
                .build();
    }

    /**
     * Establishes first-touch referral attribution.
     * Enforces the first-touch invariant: competing subsequent referral links are blocked from overwriting original referrer.
     */
    @PostMapping("/api/v1/referrals/attributions/establish")
    public ResponseEntity<ApiResponse<AttributionEstablishmentResultDto>> establishAttribution(
            @Valid @RequestBody EstablishAttributionRequest request,
            Authentication authentication) {

        log.info("REST: Establishing first-touch attribution for token [prefix: {}]",
                request.getReferralToken() != null && request.getReferralToken().length() >= 8
                        ? request.getReferralToken().substring(0, 8) + "..." : "unknown");

        AttributionEstablishmentResultDto result = attributionService.establishAttribution(authentication, request);

        return ResponseEntity.ok(ApiResponse.success(result.getMessage(), result));
    }

    /**
     * Associates an established attribution with a newly submitted candidate job application.
     */
    @PostMapping("/api/v1/referrals/attributions/associate-application")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<ReferralAttributionDto>> associateApplication(
            @Valid @RequestBody AssociateApplicationRequest request,
            @RequestParam(required = false) Long companyId,
            Authentication authentication) {

        log.info("REST: Associating referral attribution with application ID: {}, jobId: {}",
                request.getApplicationId(), request.getJobId());

        ReferralAttributionDto attribution = attributionService.associateApplication(
                null,
                companyId,
                request.getJobId(),
                request.getApplicationId(),
                request.getReferralToken()
        );

        return ResponseEntity.ok(ApiResponse.success("Application associated with referral attribution", attribution));
    }

    /**
     * Retrieves attribution history for the authenticated candidate.
     */
    @GetMapping("/api/v1/referrals/attributions/me")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<List<CandidateAttributionSummaryDto>>> getMyAttributions(
            Authentication authentication) {

        log.info("REST: Fetching personal referral attributions for candidate");
        List<CandidateAttributionSummaryDto> attributions = attributionService.getMyAttributions(authentication);

        return ResponseEntity.ok(ApiResponse.success("Candidate attributions retrieved successfully", attributions));
    }

    /**
     * Retrieves company-scoped attributions for recruiters and administrators.
     */
    @GetMapping("/api/v1/referrals/attributions")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<List<ReferralAttributionDto>>> getCompanyAttributions(
            @RequestParam Long companyId,
            @RequestParam(required = false) Long campaignId,
            @RequestParam(required = false) Long jobId,
            @RequestParam(required = false) Long candidateUserId,
            @RequestParam(required = false) AttributionStatus status,
            Authentication authentication) {

        log.info("REST: Fetching company referral attributions for companyId={}", companyId);
        List<ReferralAttributionDto> attributions = attributionService.getCompanyAttributions(
                authentication, companyId, campaignId, jobId, candidateUserId, status);

        return ResponseEntity.ok(ApiResponse.success("Company attributions retrieved successfully", attributions));
    }

    /**
     * Retrieves an attribution record by ID.
     */
    @GetMapping("/api/v1/referrals/attributions/{id}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<ReferralAttributionDto>> getAttributionById(
            @PathVariable Long id,
            @RequestParam Long companyId,
            Authentication authentication) {

        log.info("REST: Fetching referral attribution id={} for companyId={}", id, companyId);
        ReferralAttributionDto attribution = attributionService.getAttributionById(authentication, companyId, id);

        return ResponseEntity.ok(ApiResponse.success("Referral attribution retrieved successfully", attribution));
    }
}

