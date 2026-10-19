package com.hyrrapp.modules.billing.contract.dto;

import com.hyrrapp.modules.billing.contract.domain.ContractDiscountType;
import com.hyrrapp.modules.billing.contract.domain.ContractPaymentTerms;
import com.hyrrapp.modules.billing.contract.domain.ContractRenewalPolicy;
import com.hyrrapp.modules.billing.contract.domain.ContractType;
import com.hyrrapp.modules.billing.entity.BillingInterval;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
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
public class CreateContractRequest {

    private String contractNumber;

    @NotNull(message = "Company ID is required")
    private Long companyId;

    private Long billingAccountId;

    @NotBlank(message = "Contract title is required")
    private String title;

    private String description;

    private ContractType contractType;

    private String currency;

    @NotNull(message = "Start date is required")
    private LocalDateTime startDate;

    @NotNull(message = "End date is required")
    private LocalDateTime endDate;

    private LocalDateTime renewalDate;

    private ContractRenewalPolicy renewalPolicy;

    private ContractPaymentTerms paymentTerms;

    private BillingInterval billingInterval;

    @NotNull(message = "Plan ID is required")
    private Long planId;

    private Long planVersionId;

    private String customPlanName;

    @Min(value = 1, message = "Committed seats must be at least 1")
    private Integer committedSeats;

    @DecimalMin(value = "0.0", message = "Additional seat price cannot be negative")
    private BigDecimal additionalSeatPrice;

    @NotNull(message = "Negotiated price is required")
    @DecimalMin(value = "0.0", message = "Negotiated price cannot be negative")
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
