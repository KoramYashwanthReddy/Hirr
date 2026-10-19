package com.hyrrapp.modules.billing.dto.publishing;

import com.hyrrapp.modules.billing.entity.BillingInterval;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BillingConfigurationDto {
    @Builder.Default
    private List<String> supportedCurrencies = new ArrayList<>();
    private String defaultCurrency;
    @Builder.Default
    private List<BillingInterval> supportedIntervals = new ArrayList<>();
    private boolean approvalRequiredForPublication;
    private boolean allowSelfApproval;
    private int maxSchedulingDaysAhead;
    private int defaultTrialDays;
    private int gracePeriodDays;
    private int dunningMaxRetryCount;
    private String prorationMode;
    private boolean taxCalculationEnabled;
    private boolean publicCheckoutEnabled;
    private String lastUpdatedBy;
    private Instant lastUpdatedAt;
}
