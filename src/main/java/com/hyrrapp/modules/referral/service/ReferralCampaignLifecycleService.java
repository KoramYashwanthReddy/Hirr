package com.hyrrapp.modules.referral.service;

import com.hyrrapp.modules.referral.dto.*;
import com.hyrrapp.modules.referral.model.ReferralCampaignStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;

import java.time.LocalDateTime;

/**
 * Service contract for Module 10: Enterprise Referral Campaign Lifecycle Management.
 */
public interface ReferralCampaignLifecycleService {

    ReferralCampaignDto createCampaign(
            Authentication authentication,
            Long companyId,
            ReferralCampaignCreateRequest request
    );

    Page<ReferralCampaignDto> listCampaigns(
            Authentication authentication,
            Long companyId,
            ReferralCampaignStatus status,
            String searchQuery,
            Pageable pageable
    );

    default Page<ReferralCampaignDto> listCampaigns(
            Authentication authentication,
            Long companyId,
            ReferralCampaignStatus status,
            String searchQuery,
            Long jobId,
            Pageable pageable
    ) {
        return listCampaigns(authentication, companyId, status, searchQuery, pageable);
    }

    RecruiterReferralWorkspaceSummaryDto getWorkspaceSummary(
            Authentication authentication,
            Long companyId
    );

    ReferralCampaignParticipationSummaryDto getCampaignParticipationSummary(
            Authentication authentication,
            Long companyId,
            Long campaignId
    );

    ReferralCampaignDto getCampaignById(
            Authentication authentication,
            Long companyId,
            Long campaignId
    );

    ReferralCampaignDto updateCampaign(
            Authentication authentication,
            Long companyId,
            Long campaignId,
            ReferralCampaignUpdateRequest request
    );

    ReferralCampaignActivationReadinessDto evaluateActivationReadiness(
            Authentication authentication,
            Long companyId,
            Long campaignId
    );

    ReferralCampaignDto transitionCampaignState(
            Authentication authentication,
            Long companyId,
            Long campaignId,
            ReferralCampaignTransitionRequest request
    );

    ReferralCampaignDto scheduleCampaign(
            Authentication authentication,
            Long companyId,
            Long campaignId,
            LocalDateTime scheduledStartDate,
            LocalDateTime scheduledEndDate
    );

    ReferralCampaignDto activateCampaign(
            Authentication authentication,
            Long companyId,
            Long campaignId
    );

    ReferralCampaignDto pauseCampaign(
            Authentication authentication,
            Long companyId,
            Long campaignId,
            String reason
    );

    ReferralCampaignDto resumeCampaign(
            Authentication authentication,
            Long companyId,
            Long campaignId
    );

    ReferralCampaignDto closeCampaign(
            Authentication authentication,
            Long companyId,
            Long campaignId,
            String reason
    );

    ReferralCampaignDto cancelCampaign(
            Authentication authentication,
            Long companyId,
            Long campaignId,
            String reason
    );

    ReferralCampaignDto archiveCampaign(
            Authentication authentication,
            Long companyId,
            Long campaignId
    );

    Page<ReferralCampaignLifecycleHistoryDto> getCampaignLifecycleHistory(
            Authentication authentication,
            Long companyId,
            Long campaignId,
            Pageable pageable
    );

    ReferralCampaignSchedulerSweepResultDto runScheduledLifecycleSweep(
            Authentication authentication,
            Long companyId
    );
}

