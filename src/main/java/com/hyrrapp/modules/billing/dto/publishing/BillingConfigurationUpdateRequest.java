package com.hyrrapp.modules.billing.dto.publishing;

import com.hyrrapp.modules.billing.entity.BillingInterval;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BillingConfigurationUpdateRequest {
    private List<String> supportedCurrencies;
    private String defaultCurrency;
    private List<BillingInterval> supportedIntervals;
    private Boolean approvalRequiredForPublication;
    private Boolean allowSelfApproval;
    private Integer maxSchedulingDaysAhead;
    private Integer defaultTrialDays;
    private Integer gracePeriodDays;
    private Integer dunningMaxRetryCount;
    private String prorationMode;
    private Boolean taxCalculationEnabled;
    private Boolean publicCheckoutEnabled;

    @NotBlank(message = "changeReason is required for auditing")
    private String changeReason;
}
