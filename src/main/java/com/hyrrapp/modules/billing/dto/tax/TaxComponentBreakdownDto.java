package com.hyrrapp.modules.billing.dto.tax;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TaxComponentBreakdownDto {
    private String componentName;
    private BigDecimal rate;
    private BigDecimal taxAmount;
    private Boolean isCompound;
    private Integer calculationOrder;
}
