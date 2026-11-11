package com.hyrrapp.modules.referral.tax.dto;

import com.hyrrapp.modules.referral.tax.enums.TaxClassificationStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.math.BigDecimal;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReviewTaxClassificationRequest {

    @NotNull(message = "Target classification status is required")
    private TaxClassificationStatus targetStatus;

    private BigDecimal overrideWithholdingAmount;

    @NotBlank(message = "Review decision reason is mandatory")
    private String decisionReason;
}
