package com.hyrrapp.modules.billing.exception.dto;

import com.hyrrapp.modules.billing.exception.domain.ExceptionRiskLevel;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UpdateSubscriptionExceptionRequest {

    private String title;
    private String justification;
    private String internalNotes;
    private ExceptionRiskLevel riskLevel;

    private String targetFeatureCode;
    private String targetMetricKey;
    private Integer requestedSeatLimit;
    private BigDecimal requestedQuotaLimit;
    private LocalDateTime requestedDateValue;
    private String customValueJson;

    private LocalDateTime effectiveFrom;
    private LocalDateTime effectiveTo;
    private Long assignedReviewerUserId;
}
