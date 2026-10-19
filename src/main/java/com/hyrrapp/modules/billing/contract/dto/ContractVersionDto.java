package com.hyrrapp.modules.billing.contract.dto;

import com.hyrrapp.modules.billing.contract.domain.ContractDiscountType;
import com.hyrrapp.modules.billing.contract.domain.ContractVersionStatus;
import com.hyrrapp.modules.billing.entity.BillingInterval;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ContractVersionDto {

    private Long id;
    private Long contractId;
    private Integer versionNumber;
    private ContractVersionStatus status;
    private Long planId;
    private String planName;
    private String planCode;
    private Long planVersionId;
    private String customPlanName;
    private String currency;
    private BillingInterval billingInterval;
    private BigDecimal negotiatedPrice;
    private Integer committedSeats;
    private BigDecimal additionalSeatPrice;
    private ContractDiscountType discountType;
    private BigDecimal discountValue;
    private LocalDateTime effectiveStartDate;
    private LocalDateTime effectiveEndDate;
    private String changeReason;
    private Long previousVersionId;
    private String approvedByEmail;
    private LocalDateTime approvedAt;
    private String createdByEmail;
    private LocalDateTime createdAt;
}
