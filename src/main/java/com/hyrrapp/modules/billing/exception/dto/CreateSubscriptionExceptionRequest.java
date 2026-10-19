package com.hyrrapp.modules.billing.exception.dto;

import com.hyrrapp.modules.billing.exception.domain.ExceptionRiskLevel;
import com.hyrrapp.modules.billing.exception.domain.SubscriptionExceptionType;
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
public class CreateSubscriptionExceptionRequest {

    @NotNull(message = "Company ID is required")
    private Long companyId;

    private Long billingAccountId;

    private Long subscriptionId;

    private Long contractId;

    @NotNull(message = "Exception type is required")
    private SubscriptionExceptionType exceptionType;

    @Builder.Default
    private ExceptionRiskLevel riskLevel = ExceptionRiskLevel.MEDIUM;

    @NotBlank(message = "Title is required")
    private String title;

    @NotBlank(message = "Justification is required")
    private String justification;

    private String internalNotes;

    // Scoped resources
    private String targetFeatureCode;
    private String targetMetricKey;
    private Integer requestedSeatLimit;
    private BigDecimal requestedQuotaLimit;
    private LocalDateTime requestedDateValue;
    private String customValueJson;

    @NotNull(message = "Effective from timestamp is required")
    private LocalDateTime effectiveFrom;

    private LocalDateTime effectiveTo;

    private Long assignedReviewerUserId;
}
