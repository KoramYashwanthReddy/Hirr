package com.hyrrapp.modules.billing.quota.dto;

import lombok.*;

import java.math.BigDecimal;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class QuotaStatusDto {

    private String metricKey;
    private String displayName;
    private String featureKey;
    private BigDecimal currentUsage;
    private BigDecimal activeReservations;
    private BigDecimal totalConsumed;
    private BigDecimal configuredLimit;
    private BigDecimal remainingAllowance;
    private boolean unlimited;
    private boolean quotaExceeded;
    private boolean nearLimitWarning;
    private Double percentConsumed;
    private String enforcementMode;
    private String measurementUnit;
}
