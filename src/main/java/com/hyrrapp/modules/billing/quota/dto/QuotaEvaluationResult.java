package com.hyrrapp.modules.billing.quota.dto;

import com.hyrrapp.modules.billing.quota.QuotaDecision;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class QuotaEvaluationResult {

    private QuotaDecision decision;
    private boolean allowed;
    private String metricKey;
    private String featureKey;
    private BigDecimal currentUsage;
    private BigDecimal activeReservations;
    private BigDecimal configuredLimit;
    private boolean unlimited;
    private BigDecimal remainingAllowance;
    private BigDecimal requestedQuantity;
    private Double percentConsumed;
    private boolean nearLimitWarning;
    private Double warningThresholdPercent;
    private LocalDateTime periodStart;
    private LocalDateTime periodEnd;
    private String explanation;
    private String reservationKey;
}
