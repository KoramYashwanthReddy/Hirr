package com.hyrrapp.modules.billing.service;

import com.hyrrapp.modules.billing.dto.dashboard.DashboardFeatureAccessDto;
import com.hyrrapp.modules.billing.dto.dashboard.UsageDashboardSummaryDto;
import com.hyrrapp.modules.billing.dto.dashboard.UsageTrendsDto;
import org.springframework.security.core.Authentication;

import java.util.List;

public interface SubscriptionUsageDashboardService {

    UsageDashboardSummaryDto getDashboardSummary(Long companyId, Long billingAccountId, Authentication auth);

    UsageTrendsDto getUsageTrends(Long companyId, Long billingAccountId, String range, Authentication auth);

    List<DashboardFeatureAccessDto> getFeatureAccessList(Long companyId, Long billingAccountId, Authentication auth);
}
