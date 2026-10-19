package com.hyrrapp.modules.billing.lifecycle;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CancellationPreviewDto {
    private Long subscriptionId;
    private String planName;
    private BigDecimal currentPrice;
    private String currency;
    private String cancellationTiming;
    private LocalDateTime effectiveDate;
    private LocalDateTime accessRetainedUntil;
    private boolean refundEligible;
    private boolean canReverse;
    private boolean autoRenewWillBeDisabled;
    private String policySummary;
    private List<String> cancellationReasons;
}
