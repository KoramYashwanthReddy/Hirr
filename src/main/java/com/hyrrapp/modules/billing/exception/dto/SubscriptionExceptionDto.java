package com.hyrrapp.modules.billing.exception.dto;

import com.hyrrapp.modules.billing.exception.domain.ExceptionRiskLevel;
import com.hyrrapp.modules.billing.exception.domain.SubscriptionExceptionCategory;
import com.hyrrapp.modules.billing.exception.domain.SubscriptionExceptionStatus;
import com.hyrrapp.modules.billing.exception.domain.SubscriptionExceptionType;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SubscriptionExceptionDto {

    private Long id;
    private String exceptionNumber;
    private Long companyId;
    private String companyName;
    private Long billingAccountId;
    private Long subscriptionId;
    private Long contractId;

    private SubscriptionExceptionCategory category;
    private SubscriptionExceptionType exceptionType;
    private SubscriptionExceptionStatus status;
    private ExceptionRiskLevel riskLevel;

    private String title;
    private String justification;
    private String internalNotes; // masked for non-admin

    // Scoped resources
    private String targetFeatureCode;
    private String targetMetricKey;
    private Integer originalSeatLimit;
    private Integer requestedSeatLimit;
    private BigDecimal originalQuotaLimit;
    private BigDecimal requestedQuotaLimit;
    private LocalDateTime originalDateValue;
    private LocalDateTime requestedDateValue;
    private String customValueJson;

    // Effective dates
    private LocalDateTime effectiveFrom;
    private LocalDateTime effectiveTo;
    private boolean currentlyEffective;

    // Audit
    private Long requesterUserId;
    private String requesterEmail;
    private Long assignedReviewerUserId;
    private String assignedReviewerEmail;
    private Long approvedByUserId;
    private String approvedByEmail;
    private LocalDateTime approvedAt;
    private LocalDateTime activatedAt;
    private LocalDateTime expiredAt;
    private LocalDateTime revokedAt;
    private String revokedByEmail;
    private String revocationReason;
    private String failureReason;

    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
