package com.hyrrapp.modules.referral.superadmin.service;

import com.hyrrapp.modules.referral.superadmin.dto.*;

import java.time.LocalDateTime;
import java.util.List;

public interface SuperAdminReferralCommandCenterService {

    SuperAdminReferralOverviewDto getCommandCenterOverview(LocalDateTime startDate, LocalDateTime endDate, String preset);

    List<ReferralTrendPointDto> getActivityTrends(LocalDateTime startDate, LocalDateTime endDate, Integer days);

    ReferralLifecycleBreakdownDto getLifecycleBreakdown();

    SuperAdminCampaignSummaryDto getCampaignSummary();

    CreditLedgerSummaryDto getCreditLedgerSummary(LocalDateTime startDate, LocalDateTime endDate);

    OperationalExceptionsDetailDto getOperationalExceptions();
}

