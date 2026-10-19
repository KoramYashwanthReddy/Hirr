package com.hyrrapp.modules.billing.dto;

import com.hyrrapp.modules.billing.entity.PlanChangeStatus;
import com.hyrrapp.modules.billing.entity.PlanChangeTiming;
import com.hyrrapp.modules.billing.entity.PlanChangeType;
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
public class PlanChangeResultDto {

    private String operationKey;
    private Long subscriptionId;
    private Long previousPlanId;
    private Long targetPlanId;
    private String targetPlanName;
    private PlanChangeType changeType;
    private PlanChangeTiming changeTiming;
    private PlanChangeStatus status;
    private String currency;
    private BigDecimal previousPlanPrice;
    private BigDecimal targetPlanPrice;
    private BigDecimal proratedUnusedAmount;
    private BigDecimal proratedChargeAmount;
    private BigDecimal netAmountDue;
    private BigDecimal creditAmount;
    private LocalDateTime effectiveDate;
    private Long transactionId;
    private Long invoiceId;
    private LocalDateTime completedAt;
    private String message;
}
