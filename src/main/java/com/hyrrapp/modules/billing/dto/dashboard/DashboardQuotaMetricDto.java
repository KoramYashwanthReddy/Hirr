package com.hyrrapp.modules.billing.dto.dashboard;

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
public class DashboardQuotaMetricDto {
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
    private LocalDateTime periodEnd;
    private LocalDateTime resetAt;
}
