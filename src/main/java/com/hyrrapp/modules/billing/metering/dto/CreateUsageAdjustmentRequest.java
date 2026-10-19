package com.hyrrapp.modules.billing.metering.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.math.BigDecimal;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CreateUsageAdjustmentRequest {

    @NotNull(message = "Billing account ID is required")
    private Long billingAccountId;

    private Long originalRecordId;

    @NotBlank(message = "Metric key is required")
    private String metricKey;

    @NotNull(message = "Adjustment quantity is required")
    private BigDecimal adjustmentQuantity;

    @NotBlank(message = "Reason is required")
    private String reason;
}
