package com.hyrrapp.modules.billing.dto.tax;

import com.hyrrapp.modules.billing.entity.TaxPricingMode;
import com.hyrrapp.modules.billing.entity.TaxRuleStatus;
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
public class TaxRuleResponseDto {

    private Long id;
    private String ruleIdentifier;
    private String jurisdictionCode;
    private String categoryCode;
    private Integer version;
    private TaxPricingMode pricingMode;
    private BigDecimal totalTaxRate;
    private String roundingMode;
    private LocalDateTime effectiveFrom;
    private LocalDateTime effectiveTo;
    private TaxRuleStatus status;
    private Boolean exemptionEligible;
    private Boolean reverseChargeEligible;
    private Integer priority;
    private String createdBy;
    private String publishedBy;

    @Builder.Default
    private List<TaxRuleComponentDto> components = new ArrayList<>();

    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
