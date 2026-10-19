package com.hyrrapp.modules.billing.usage;

import com.hyrrapp.modules.billing.usage.dto.UsageRolloverDto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public interface UsageRolloverService {

    UsageRolloverDto calculateAndApplyRollover(UsagePeriodSummaryEntity closedSummary, LocalDateTime nextPeriodStart, LocalDateTime nextPeriodEnd);

    BigDecimal getActiveRolloverQuantity(Long billingAccountId, String metricKey, LocalDateTime targetTime);

    List<UsageRolloverDto> getActiveRolloversForAccount(Long billingAccountId);

    int expireStaleRollovers(LocalDateTime now);
}
