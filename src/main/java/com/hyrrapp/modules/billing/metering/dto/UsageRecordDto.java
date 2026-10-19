package com.hyrrapp.modules.billing.metering.dto;

import com.hyrrapp.modules.billing.metering.UsageRecordStatus;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UsageRecordDto {

    private Long id;
    private Long billingAccountId;
    private Long companyId;
    private Long userId;
    private String metricKey;
    private BigDecimal quantity;
    private String measurementUnit;
    private LocalDateTime eventTimestamp;
    private LocalDateTime createdAt;
    private String sourceType;
    private String sourceEventId;
    private String idempotencyKey;
    private String resourceId;
    private LocalDateTime billingPeriodStart;
    private LocalDateTime billingPeriodEnd;
    private Long subscriptionId;
    private UsageRecordStatus status;
    private Long reversalOfRecordId;
    private String metadataJson;
}
