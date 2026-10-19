package com.hyrrapp.modules.billing.dto.retention;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RetentionExecutiveSummaryDto {
    private String period;
    private String currency;

    private double customerChurnRate;
    private double subscriptionChurnRate;
    private double customerRetentionRate;
    private double subscriptionRetentionRate;

    private double renewalSuccessRate;
    private double renewalFailureRate;
    private double renewalRecoveryRate;

    private double trialConversionRate;
    private double averageDaysToConvert;
    private double reactivationRate;

    private double grossRevenueChurnRate;
    private double netRevenueRetentionRate;
    private BigDecimal churnedMrr;

    private long startingCustomersCount;
    private long lostCustomersCount;
    private long reactivatedCustomersCount;

    private long totalRenewalsDue;
    private long totalRenewalsSucceeded;
    private long totalRenewalsFailed;

    private long totalTrialsStarted;
    private long totalTrialsConverted;

    private String reportingPeriod;
    private LocalDateTime reportingCutoff;
    private String dataCompleteness;
}
