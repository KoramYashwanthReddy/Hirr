package com.hyrrapp.modules.referral.superadmin.analytics.service;

import com.hyrrapp.modules.referral.superadmin.analytics.dto.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;

/**
 * Service contract for Module 89: Referral Performance Analytics & Enterprise Reporting Dashboard.
 */
public interface ReferralPerformanceAnalyticsService {

    ReferralAnalyticsOverviewDto getOverview(Authentication auth, ReferralAnalyticsFilterRequest filter);

    ReferralConversionFunnelDto getConversionFunnel(Authentication auth, ReferralAnalyticsFilterRequest filter);

    ReferralStatusDistributionDto getStatusDistribution(Authentication auth, ReferralAnalyticsFilterRequest filter);

    ReferralPerformanceTrendDto getTrends(Authentication auth, ReferralAnalyticsFilterRequest filter);

    Page<CampaignPerformanceDto> getCampaignPerformance(Authentication auth, ReferralAnalyticsFilterRequest filter, Pageable pageable);

    Page<ReferrerPerformanceDto> getReferrerPerformance(Authentication auth, ReferralAnalyticsFilterRequest filter, Pageable pageable);

    HirrCreditsAnalyticsDto getCreditAnalytics(Authentication auth, ReferralAnalyticsFilterRequest filter);

    AnalyticsExportResultDto exportReport(Authentication auth, AnalyticsExportRequestDto exportRequest);
}

