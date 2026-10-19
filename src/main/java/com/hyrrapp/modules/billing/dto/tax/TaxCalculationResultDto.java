package com.hyrrapp.modules.billing.dto.tax;

import com.hyrrapp.modules.billing.entity.TaxPricingMode;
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
public class TaxCalculationResultDto {

    private String calculationReference;
    private String jurisdictionCode;
    private String jurisdictionName;
    private String categoryCode;
    private String ruleIdentifier;
    private Integer ruleVersion;
    private TaxPricingMode pricingMode;
    private String currency;
    private BigDecimal grossAmount;
    private BigDecimal discountAmount;
    private BigDecimal taxableAmount;
    private BigDecimal effectiveTaxRate;
    private BigDecimal totalTaxAmount;
    private BigDecimal finalTotalAmount;
    private Boolean isReverseCharge;
    private Boolean isExempt;
    private String exemptionReason;

    @Builder.Default
    private List<TaxComponentBreakdownDto> components = new ArrayList<>();

    private String provenanceNotes;
    private LocalDateTime calculatedAt;
}
