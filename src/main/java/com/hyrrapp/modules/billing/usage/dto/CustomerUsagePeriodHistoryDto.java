package com.hyrrapp.modules.billing.usage.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CustomerUsagePeriodHistoryDto {
    private Long billingAccountId;
    private Long companyId;
    private List<UsagePeriodSummaryDto> currentPeriods;
    private List<UsagePeriodSummaryDto> closedPeriods;
    private List<UsageRolloverDto> activeRollovers;
    private List<UsageOverageDto> overages;
}
