package com.hyrrapp.modules.billing.contract.dto;

import com.hyrrapp.modules.billing.contract.domain.ContractDiscountType;
import com.hyrrapp.modules.billing.entity.BillingInterval;
import lombok.*;

import java.math.BigDecimal;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ContractPricingBreakdownDto {

    private boolean contractPriceApplied;
    private Long contractId;
    private String contractNumber;
    private Long contractVersionId;
    private Integer contractVersionNumber;

    private Long planId;
    private String planName;
    private String planCode;
    private BillingInterval billingInterval;
    private String currency;

    private BigDecimal standardPlanPrice;
    private BigDecimal negotiatedBasePrice;

    private Integer committedSeats;
    private Integer requestedSeats;
    private Integer additionalSeats;
    private BigDecimal additionalSeatPrice;
    private BigDecimal additionalSeatsTotal;

    private BigDecimal subtotalBeforeDiscount;

    private ContractDiscountType discountType;
    private BigDecimal discountValue;
    private BigDecimal discountAmount;

    private BigDecimal preTaxTotal;

    private BigDecimal taxRate;
    private BigDecimal taxAmount;

    private BigDecimal finalPayableAmount;

    private String pricingExplanation;
}
