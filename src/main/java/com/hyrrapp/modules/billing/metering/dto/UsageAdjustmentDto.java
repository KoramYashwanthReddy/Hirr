package com.hyrrapp.modules.billing.metering.dto;

import com.hyrrapp.modules.billing.metering.UsageAdjustmentStatus;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UsageAdjustmentDto {

    private Long id;
    private Long billingAccountId;
    private Long originalRecordId;
    private String metricKey;
    private BigDecimal adjustmentQuantity;
    private String reason;
    private String adjustedByEmail;
    private LocalDateTime createdAt;
    private UsageAdjustmentStatus status;
}
