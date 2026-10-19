package com.hyrrapp.modules.billing.dto.tax;

import com.hyrrapp.modules.billing.entity.TaxPricingMode;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TaxRuleRequestDto {

    @NotBlank(message = "Rule identifier is required")
    private String ruleIdentifier;

    @NotBlank(message = "Jurisdiction code is required")
    private String jurisdictionCode;

    @NotBlank(message = "Category code is required")
    private String categoryCode;

    @NotNull(message = "Pricing mode is required")
    @Builder.Default
    private TaxPricingMode pricingMode = TaxPricingMode.TAX_EXCLUSIVE;

    @NotNull(message = "Total tax rate is required")
    @DecimalMin(value = "0.0000", message = "Tax rate cannot be negative")
    private BigDecimal totalTaxRate;

    @Builder.Default
    private String roundingMode = "HALF_UP";

    @NotNull(message = "Effective from date is required")
    private LocalDateTime effectiveFrom;

    private LocalDateTime effectiveTo;

    @Builder.Default
    private Boolean exemptionEligible = true;

    @Builder.Default
    private Boolean reverseChargeEligible = false;

    @Builder.Default
    private Integer priority = 100;

    @Builder.Default
    private List<TaxRuleComponentDto> components = new ArrayList<>();
}
