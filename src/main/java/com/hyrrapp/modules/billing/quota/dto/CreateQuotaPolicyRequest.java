package com.hyrrapp.modules.billing.quota.dto;

import com.hyrrapp.modules.billing.quota.QuotaEnforcementMode;
import com.hyrrapp.modules.billing.quota.QuotaLimitType;
import com.hyrrapp.modules.billing.quota.QuotaPolicyStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CreateQuotaPolicyRequest {

    @NotBlank(message = "Metric key is required")
    private String metricKey;

    private String featureKey;
    private Long planId;
    private String planCode;
    private Long billingAccountId;

    @NotNull(message = "Limit type is required")
    private QuotaLimitType limitType;

    @NotNull(message = "Limit quantity is required")
    private BigDecimal limitQuantity;

    @NotBlank(message = "Measurement unit is required")
    private String measurementUnit;

    @Builder.Default
    private String billingPeriod = "MONTHLY";

    @Builder.Default
    private QuotaEnforcementMode enforcementMode = QuotaEnforcementMode.HARD_BLOCK;

    @Builder.Default
    private BigDecimal warningThresholdPercent = BigDecimal.valueOf(80.00);

    @Builder.Default
    private QuotaPolicyStatus status = QuotaPolicyStatus.ACTIVE;

    private LocalDateTime effectiveStart;
    private LocalDateTime effectiveEnd;
}
