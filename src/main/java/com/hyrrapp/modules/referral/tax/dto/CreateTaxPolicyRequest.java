package com.hyrrapp.modules.referral.tax.dto;

import com.hyrrapp.modules.referral.tax.enums.*;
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
public class CreateTaxPolicyRequest {

    @NotBlank(message = "Policy code is required")
    private String policyCode;

    @NotBlank(message = "Policy name is required")
    private String policyName;

    private String description;

    @NotBlank(message = "Jurisdiction is required")
    private String jurisdiction;

    @NotNull(message = "Recipient category is required")
    private RecipientTaxCategory recipientCategory;

    @NotNull(message = "Reward category is required")
    private RewardTaxCategory rewardCategory;

    @NotNull(message = "Effective from date is required")
    private LocalDateTime effectiveFrom;

    private LocalDateTime effectiveUntil;

    @NotNull(message = "Calculation method is required")
    private WithholdingCalculationMethod calculationMethod;

    private BigDecimal ratePercentage;

    private BigDecimal flatAmount;

    @NotNull(message = "Withholding base type is required")
    private WithholdingBaseType withholdingBaseType;

    private BigDecimal thresholdAmount;

    private BigDecimal minWithholdingAmount;

    private BigDecimal maxWithholdingAmount;

    private Boolean requiresTaxDocumentation;

    private TaxDocumentationType requiredDocumentationType;

    private String currency;
}
