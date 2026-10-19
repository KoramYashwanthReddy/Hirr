package com.hyrrapp.modules.billing.quota.dto;

import com.hyrrapp.modules.billing.quota.QuotaEnforcementMode;
import com.hyrrapp.modules.billing.quota.QuotaLimitType;
import com.hyrrapp.modules.billing.quota.QuotaPolicyStatus;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class QuotaPolicyDto {

    private Long id;
    private String metricKey;
    private String featureKey;
    private Long planId;
    private String planCode;
    private Long billingAccountId;
    private QuotaLimitType limitType;
    private BigDecimal limitQuantity;
    private boolean unlimited;
    private String measurementUnit;
    private String billingPeriod;
    private QuotaEnforcementMode enforcementMode;
    private BigDecimal warningThresholdPercent;
    private QuotaPolicyStatus status;
    private LocalDateTime effectiveStart;
    private LocalDateTime effectiveEnd;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
