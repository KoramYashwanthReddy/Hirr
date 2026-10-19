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
public class ChurnedSubscriberDrilldownDto {
    private Long subscriptionId;
    private Long billingAccountId;
    private String planName;
    private String billingInterval;
    private String subscriberType;
    private String currency;
    private BigDecimal price;
    private BigDecimal normalizedMrr;
    private String status;
    private String cancellationReason;
    private LocalDateTime canceledAt;
    private LocalDateTime startDate;
}
