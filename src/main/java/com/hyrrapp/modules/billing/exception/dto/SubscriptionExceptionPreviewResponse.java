package com.hyrrapp.modules.billing.exception.dto;

import com.hyrrapp.modules.billing.exception.domain.ExceptionRiskLevel;
import com.hyrrapp.modules.billing.exception.domain.SubscriptionExceptionType;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SubscriptionExceptionPreviewResponse {

    private Long companyId;
    private SubscriptionExceptionType exceptionType;
    private ExceptionRiskLevel evaluatedRiskLevel;

    private String targetResource;
    private String currentValueDisplay;
    private String requestedValueDisplay;

    private Integer standardSeatLimit;
    private Integer previewSeatLimit;

    private BigDecimal standardQuotaLimit;
    private BigDecimal previewQuotaLimit;

    private LocalDateTime standardDateValue;
    private LocalDateTime previewDateValue;

    private boolean conflictDetected;
    private List<String> conflictDescriptions;

    private boolean eligibleForAutoApproval;
    private String requiredApprovalTier;
    private String policyNotes;
}
