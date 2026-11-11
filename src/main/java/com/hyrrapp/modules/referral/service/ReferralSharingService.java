package com.hyrrapp.modules.referral.service;

import com.hyrrapp.modules.referral.dto.*;
import org.springframework.security.core.Authentication;

import java.util.List;

/**
 * Service contract for Module 15: Multi-Channel Referral Link Distribution & Sharing Integration.
 */
public interface ReferralSharingService {

    /**
     * Retrieves eligible shareable referral links for the authenticated user and company scope.
     */
    List<ShareableReferralLinkDto> getShareableLinks(
            Authentication authentication,
            Long companyId,
            Long campaignId,
            Long jobId
    );

    /**
     * Prepares and returns a complete multi-channel sharing payload containing the canonical
     * referral URL, suggested invitation copy, pre-encoded external channel links, and lifecycle metadata.
     */
    ReferralSharingPayloadDto getSharingPayload(
            Authentication authentication,
            Long companyId,
            Long tokenId
    );

    /**
     * Records an observable sharing interaction (copy to clipboard, native share, channel handoff, etc.)
     * for operational observability and distribution telemetry with idempotent safety.
     */
    ReferralShareInteractionDto recordShareInteraction(
            Authentication authentication,
            Long companyId,
            Long tokenId,
            RecordShareInteractionRequest request,
            String userAgent,
            String clientIp
    );

    /**
     * Returns an aggregated breakdown of sharing interactions by channel and outcome for a given token.
     */
    ShareInteractionSummaryDto getShareInteractionSummary(
            Authentication authentication,
            Long companyId,
            Long tokenId
    );
}

