package com.hyrrapp.modules.billing.contract.dto;

import com.hyrrapp.modules.billing.contract.domain.ContractDiscountType;
import com.hyrrapp.modules.billing.contract.domain.ContractPaymentTerms;
import com.hyrrapp.modules.billing.contract.domain.ContractRenewalPolicy;
import com.hyrrapp.modules.billing.contract.domain.ContractType;
import com.hyrrapp.modules.billing.entity.BillingInterval;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UpdateContractRequest {

    private String title;
    private String description;
    private ContractType contractType;
    private String currency;
    private LocalDateTime startDate;
    private LocalDateTime endDate;
    private LocalDateTime renewalDate;
    private ContractRenewalPolicy renewalPolicy;
    private ContractPaymentTerms paymentTerms;
    private BillingInterval billingInterval;
    private Long planId;
    private Long planVersionId;
    private String customPlanName;
    private Integer committedSeats;
    private BigDecimal additionalSeatPrice;
    private BigDecimal negotiatedPrice;
    private ContractDiscountType discountType;
    private BigDecimal discountValue;
    private BigDecimal minimumFinancialCommitment;
    private String overageTermsJson;
    private String taxConfigJson;
    private String contractOwnerEmail;
    private String salesRepEmail;
    private String financeReviewerEmail;
    private String internalNotes;
}
