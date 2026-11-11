package com.hyrrapp.modules.referral.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.referral.dto.*;
import com.hyrrapp.modules.referral.service.ReferralSharingService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * REST Controller for Module 15: Multi-Channel Referral Link Distribution & Sharing Integration.
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/referrals")
@RequiredArgsConstructor
public class ReferralSharingController {

    private final ReferralSharingService sharingService;

    @GetMapping("/shareable-links")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<List<ShareableReferralLinkDto>>> getShareableLinks(
            @RequestParam(required = false) Long companyId,
            @RequestParam(required = false) Long campaignId,
            @RequestParam(required = false) Long jobId,
            Authentication authentication) {

        log.info("REST: Fetching shareable referral links for companyId={}, campaignId={}, jobId={}",
                companyId, campaignId, jobId);
        List<ShareableReferralLinkDto> links = sharingService.getShareableLinks(
                authentication, companyId, campaignId, jobId);

        return ResponseEntity.ok(ApiResponse.success("Shareable referral links retrieved successfully", links));
    }

    @GetMapping({"/tokens/{tokenId}/sharing-payload", "/links/{tokenId}/sharing-payload"})
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<ReferralSharingPayloadDto>> getSharingPayload(
            @PathVariable Long tokenId,
            @RequestParam(required = false) Long companyId,
            Authentication authentication) {

        log.info("REST: Generating multi-channel sharing payload for tokenId={}, companyId={}",
                tokenId, companyId);
        ReferralSharingPayloadDto payload = sharingService.getSharingPayload(
                authentication, companyId, tokenId);

        return ResponseEntity.ok(ApiResponse.success("Referral sharing payload generated successfully", payload));
    }

    @PostMapping({"/tokens/{tokenId}/share-interactions", "/links/{tokenId}/share-interactions"})
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<ReferralShareInteractionDto>> recordShareInteraction(
            @PathVariable Long tokenId,
            @RequestParam(required = false) Long companyId,
            @Valid @RequestBody RecordShareInteractionRequest request,
            @RequestHeader(value = "User-Agent", required = false) String userAgent,
            HttpServletRequest servletRequest,
            Authentication authentication) {

        String clientIp = resolveClientIp(servletRequest);
        log.info("REST: Recording share interaction for tokenId={}, companyId={}, channel={}, outcome={}",
                tokenId, companyId, request.getChannel(), request.getOutcome());

        ReferralShareInteractionDto result = sharingService.recordShareInteraction(
                authentication, companyId, tokenId, request, userAgent, clientIp);

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Share interaction recorded successfully", result));
    }

    @GetMapping({"/tokens/{tokenId}/share-interactions/summary", "/links/{tokenId}/share-interactions/summary"})
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<ShareInteractionSummaryDto>> getShareInteractionSummary(
            @PathVariable Long tokenId,
            @RequestParam(required = false) Long companyId,
            Authentication authentication) {

        log.info("REST: Fetching share interaction summary for tokenId={}, companyId={}", tokenId, companyId);
        ShareInteractionSummaryDto summary = sharingService.getShareInteractionSummary(
                authentication, companyId, tokenId);

        return ResponseEntity.ok(ApiResponse.success("Share interaction summary retrieved successfully", summary));
    }

    private String resolveClientIp(HttpServletRequest request) {
        if (request == null) return null;
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.trim().isEmpty() && !"unknown".equalsIgnoreCase(forwarded)) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }
}

