package com.hyrrapp.modules.referral.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.referral.dto.*;
import com.hyrrapp.modules.referral.model.TokenStatus;
import com.hyrrapp.modules.referral.service.ReferralTokenService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * REST Controller for Module 13 & 14: Referral Token Generation, Link Lifecycle, Expiration & Revocation Management.
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/referrals")
@RequiredArgsConstructor
public class ReferralTokenController {

    private final ReferralTokenService tokenService;

    @PostMapping("/campaigns/{campaignId}/tokens")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<ReferralTokenDto>> generateToken(
            @PathVariable Long campaignId,
            @RequestParam(required = false) Long companyId,
            @Valid @RequestBody(required = false) GenerateReferralTokenRequest request,
            Authentication authentication) {

        log.info("REST: Generating secure referral token for campaign id={}, companyId={}", campaignId, companyId);
        ReferralTokenDto created = tokenService.generateToken(
                authentication,
                companyId,
                campaignId,
                request != null ? request : new GenerateReferralTokenRequest()
        );

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Referral token generated successfully", created));
    }

    @GetMapping("/campaigns/{campaignId}/tokens")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<List<ReferralTokenDto>>> getTokensForCampaign(
            @PathVariable Long campaignId,
            @RequestParam(required = false) Long companyId,
            @RequestParam(required = false) TokenStatus status,
            Authentication authentication) {

        log.info("REST: Fetching referral tokens for campaign id={}, companyId={}, status={}", campaignId, companyId, status);
        List<ReferralTokenDto> tokens = tokenService.getTokensForCampaign(
                authentication, companyId, campaignId, status);

        return ResponseEntity.ok(ApiResponse.success("Referral tokens retrieved successfully", tokens));
    }

    @GetMapping("/tokens/{tokenId}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<ReferralTokenDto>> getTokenById(
            @PathVariable Long tokenId,
            @RequestParam(required = false) Long companyId,
            Authentication authentication) {

        log.info("REST: Fetching referral token id={}, companyId={}", tokenId, companyId);
        ReferralTokenDto token = tokenService.getTokenById(authentication, companyId, tokenId);

        return ResponseEntity.ok(ApiResponse.success("Referral token retrieved successfully", token));
    }

    @GetMapping("/tokens/resolve/{tokenValue}")
    public ResponseEntity<ApiResponse<PublicReferralTokenResolutionDto>> resolvePublicToken(
            @PathVariable String tokenValue) {

        log.info("REST: Public resolution for referral token value [prefix: {}]",
                tokenValue != null && tokenValue.length() >= 8 ? tokenValue.substring(0, 8) + "..." : "unknown");
        PublicReferralTokenResolutionDto resolved = tokenService.resolvePublicToken(tokenValue);

        return ResponseEntity.ok(ApiResponse.success("Referral token resolved successfully", resolved));
    }

    // Module 14: Lifecycle, Expiration & Revocation Endpoints

    @PostMapping("/tokens/{tokenId}/revoke")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<ReferralTokenDto>> revokeToken(
            @PathVariable Long tokenId,
            @RequestParam(required = false) Long companyId,
            @Valid @RequestBody(required = false) RevokeReferralTokenRequest request,
            Authentication authentication) {

        log.info("REST: Revoking referral token id={}, companyId={}", tokenId, companyId);
        ReferralTokenDto revoked = tokenService.revokeToken(authentication, companyId, tokenId, request);

        return ResponseEntity.ok(ApiResponse.success("Referral token revoked successfully", revoked));
    }

    @PutMapping("/tokens/{tokenId}/expiration")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<ReferralTokenDto>> extendTokenExpiration(
            @PathVariable Long tokenId,
            @RequestParam(required = false) Long companyId,
            @Valid @RequestBody ExtendTokenExpirationRequest request,
            Authentication authentication) {

        log.info("REST: Extending referral token expiration id={}, companyId={}, newExpiresAt={}",
                tokenId, companyId, request.getNewExpiresAt());
        ReferralTokenDto updated = tokenService.extendTokenExpiration(authentication, companyId, tokenId, request);

        return ResponseEntity.ok(ApiResponse.success("Referral token expiration extended successfully", updated));
    }

    @PostMapping("/tokens/sweep-expired")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
    public ResponseEntity<ApiResponse<Map<String, Object>>> sweepExpiredTokens() {
        log.info("REST: Administrator-triggered manual sweep for expired referral tokens");
        int count = tokenService.sweepExpiredTokens();

        return ResponseEntity.ok(ApiResponse.success(
                "Expired referral tokens sweep completed",
                Map.of("sweptCount", count)
        ));
    }
}
