package com.hyrrapp.modules.billing.dto.dashboard;

import com.hyrrapp.modules.billing.seat.dto.CompanySeatInventoryDto;
import com.hyrrapp.modules.billing.usage.dto.UsageOverageDto;
import com.hyrrapp.modules.billing.usage.dto.UsageRolloverDto;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UsageDashboardSummaryDto {
    private Long billingAccountId;
    private Long companyId;
    private String companyName;
    private String accountType;
    private DashboardSubscriptionDto subscription;
    private List<DashboardQuotaMetricDto> quotas;
    private List<DashboardFeatureAccessDto> features;
    private CompanySeatInventoryDto seats;
    private List<UsageRolloverDto> rollovers;
    private List<UsageOverageDto> overages;
    private List<DashboardUsageAlertDto> alerts;
    private LocalDateTime dataFreshnessTimestamp;
}
