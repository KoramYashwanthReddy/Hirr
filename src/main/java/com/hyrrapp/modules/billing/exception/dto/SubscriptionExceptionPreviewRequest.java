package com.hyrrapp.modules.billing.exception.dto;

import com.hyrrapp.modules.billing.exception.domain.SubscriptionExceptionType;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SubscriptionExceptionPreviewRequest {

    @NotNull(message = "Company ID is required")
    private Long companyId;

    private Long subscriptionId;

    @NotNull(message = "Exception type is required")
    private SubscriptionExceptionType exceptionType;

    private String targetFeatureCode;
    private String targetMetricKey;
    private Integer requestedSeatLimit;
    private BigDecimal requestedQuotaLimit;
    private LocalDateTime requestedDateValue;

    private LocalDateTime effectiveFrom;
    private LocalDateTime effectiveTo;
}
