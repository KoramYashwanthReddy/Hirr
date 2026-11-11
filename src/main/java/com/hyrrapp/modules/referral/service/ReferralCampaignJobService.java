package com.hyrrapp.modules.referral.service;

import com.hyrrapp.modules.referral.dto.*;
import com.hyrrapp.modules.referral.model.ReferralCampaignJobStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;

import java.util.List;

/**
 * Service contract for Module 11: Job-Specific Referral Campaign Configuration.
 */
public interface ReferralCampaignJobService {

    List<ReferralCampaignJobDto> getAssociatedJobs(
            Authentication authentication,
            Long companyId,
            Long campaignId,
            ReferralCampaignJobStatus statusFilter);

    ReferralCampaignJobDto associateJob(
            Authentication authentication,
            Long companyId,
            Long campaignId,
            AssociateJobToCampaignRequest request);

    ReferralCampaignJobDto updateJobAssociation(
            Authentication authentication,
            Long companyId,
            Long campaignId,
            Long jobId,
            UpdateCampaignJobRequest request);

    ReferralCampaignJobDto removeJobAssociation(
            Authentication authentication,
            Long companyId,
            Long campaignId,
            Long jobId);

    Page<AvailableJobSummaryDto> searchAvailableJobs(
            Authentication authentication,
            Long companyId,
            Long campaignId,
            String query,
            Pageable pageable);

    boolean hasEligibleActiveJobs(Long companyId, Long campaignId);
}

