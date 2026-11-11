package com.hyrrapp.modules.referral.service;

import com.hyrrapp.modules.referral.dto.CandidateCampaignDiscoveryDto;
import com.hyrrapp.modules.referral.dto.CandidateReferralLinkResponseDto;
import com.hyrrapp.modules.referral.dto.CreateOrGetReferralLinkRequest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;

/**
 * Service orchestrating candidate campaign discovery, referral link generation, and sharing drawer payloads (Module 74).
 */
public interface CandidateReferralSharingService {

    /**
     * Discovers active, eligible referral campaigns for the authenticated candidate with search and pagination.
     */
    Page<CandidateCampaignDiscoveryDto> discoverCampaigns(
            Authentication authentication,
            String search,
            Long companyId,
            Pageable pageable
    );

    /**
     * Authoritatively creates or idempotently retrieves a candidate's referral link for an active campaign.
     */
    CandidateReferralLinkResponseDto createOrGetReferralLink(
            Authentication authentication,
            CreateOrGetReferralLinkRequest request
    );

    /**
     * Retrieves the sharing drawer details and formatted share text for an existing campaign/job.
     */
    CandidateReferralLinkResponseDto getSharingDetails(
            Authentication authentication,
            Long campaignId,
            Long jobId
    );
}

