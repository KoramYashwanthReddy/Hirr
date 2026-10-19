package com.hyrrapp.modules.billing.metering;

import com.hyrrapp.modules.billing.metering.dto.AccountUsageSummaryDto;
import com.hyrrapp.modules.billing.metering.dto.MetricUsageSummaryDto;
import org.springframework.security.core.Authentication;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public interface UsageAggregationService {

    BigDecimal getAggregateUsage(Long billingAccountId, String metricKey, LocalDateTime start, LocalDateTime end);

    BigDecimal getCurrentPeriodUsage(Long billingAccountId, String metricKey);

    AccountUsageSummaryDto getAccountUsageSummary(Long billingAccountId);

    AccountUsageSummaryDto getTenantUsageSummary(Long billingAccountId, Long companyId, Authentication auth);

    MetricUsageSummaryDto getMetricUsageSummary(Long billingAccountId, String metricKey);
}
