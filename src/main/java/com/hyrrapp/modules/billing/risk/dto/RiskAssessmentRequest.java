package com.hyrrapp.modules.billing.risk.dto;

import com.hyrrapp.modules.billing.risk.RiskAssessmentType;
import com.hyrrapp.modules.billing.risk.RiskSubjectType;
import lombok.*;

import java.math.BigDecimal;
import java.util.Map;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RiskAssessmentRequest {

    private RiskAssessmentType assessmentType;
    private RiskSubjectType subjectType;
    private String subjectId;
    private String paymentOrderId;
    private Long paymentTransactionId;
    private Long billingAccountId;
    private Long companyId;
    private Long userId;
    private BigDecimal amount;
    private String currency;
    private String clientIp;
    private String correlationId;
    private String idempotencyKey;
    private Map<String, Object> metadata;
}
