package com.hyrrapp.modules.referral.service;

import com.hyrrapp.modules.referral.budget.dto.AllocateCampaignBudgetRequest;
import com.hyrrapp.modules.referral.budget.dto.CampaignBudgetDto;
import com.hyrrapp.modules.referral.dto.*;
import com.hyrrapp.modules.referral.model.ReferralCampaignStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Service interface for Module 80: Company Referral Budget, Bounty & Campaign Analytics UI.
 */
public interface ReferralBudgetAnalyticsService {

    CompanyReferralBudgetOverviewDto getCompanyBudgetOverview(Authentication authentication, Long companyId, String currency);

    Page<CampaignBudgetPerformanceDto> listCampaignsPerformance(
            Authentication authentication,
            Long companyId,
            String search,
            ReferralCampaignStatus status,
            LocalDateTime startDate,
            LocalDateTime endDate,
            Pageable pageable
    );

    CampaignBudgetPerformanceDto getCampaignPerformance(
            Authentication authentication,
            Long companyId,
            Long campaignId,
            LocalDateTime startDate,
            LocalDateTime endDate
    );

    List<CampaignAllocationHistoryItemDto> getCampaignAllocations(
            Authentication authentication,
            Long companyId,
            Long campaignId
    );

    CampaignBudgetDto allocateCampaignBudget(
            Authentication authentication,
            Long companyId,
            Long campaignId,
            AllocateCampaignBudgetRequest request
    );

    CampaignBudgetPerformanceDto updateCampaignRewardConfig(
            Authentication authentication,
            Long companyId,
            Long campaignId,
            CampaignRewardConfigUpdateRequest request
    );

    CampaignComparisonSummaryDto compareCampaigns(
            Authentication authentication,
            Long companyId,
            List<Long> campaignIds
    );
}

