package com.hyrrapp.modules.referral.service;

import com.hyrrapp.modules.referral.dto.*;
import com.hyrrapp.modules.referral.model.TokenStatus;
import org.springframework.security.core.Authentication;

import java.util.List;

public interface ReferralTokenService {

    ReferralTokenDto generateToken(
            Authentication authentication,
            Long companyId,
            Long campaignId,
            GenerateReferralTokenRequest request);

    ReferralTokenDto getTokenById(
            Authentication authentication,
            Long companyId,
            Long tokenId);

    List<ReferralTokenDto> getTokensForCampaign(
            Authentication authentication,
            Long companyId,
            Long campaignId,
            TokenStatus statusFilter);

    PublicReferralTokenResolutionDto resolvePublicToken(String tokenValue);

    // Module 14: Lifecycle, Expiration & Revocation Operations
    ReferralTokenDto revokeToken(
            Authentication authentication,
            Long companyId,
            Long tokenId,
            RevokeReferralTokenRequest request);

    ReferralTokenDto extendTokenExpiration(
            Authentication authentication,
            Long companyId,
            Long tokenId,
            ExtendTokenExpirationRequest request);

    int sweepExpiredTokens();
}
