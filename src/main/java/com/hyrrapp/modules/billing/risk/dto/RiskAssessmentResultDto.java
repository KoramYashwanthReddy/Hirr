package com.hyrrapp.modules.billing.risk.dto;

import com.hyrrapp.modules.billing.risk.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RiskAssessmentResultDto {

    private String assessmentId;
    private RiskAssessmentType assessmentType;
    private RiskSubjectType subjectType;
    private String subjectId;
    private String paymentOrderId;
    private Long paymentTransactionId;
    private Long billingAccountId;
    private Long companyId;
    private Long userId;
    private Integer riskScore;
    private RiskCategory riskCategory;
    private RiskDecision recommendedDecision;
    private RiskDecision appliedDecision;
    private RiskAssessmentStatus assessmentStatus;
    private String policyId;
    private Integer policyVersion;
    private Long processingDurationMs;
    private String correlationId;
    private String clientIp;
    private String safeSummary;
    @Builder.Default
    private List<RiskSignalDto> signals = new ArrayList<>();
    private LocalDateTime createdAt;
}
