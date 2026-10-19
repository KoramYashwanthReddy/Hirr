package com.hyrrapp.modules.billing.dto.tax;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TaxRuleComponentDto {

    private Long id;

    @NotBlank(message = "Component name is required")
    private String componentName;

    @NotNull(message = "Rate is required")
    @DecimalMin(value = "0.0000", message = "Rate must be non-negative")
    private BigDecimal rate;

    @Builder.Default
    private Boolean isCompound = false;

    @Builder.Default
    private Integer calculationOrder = 1;
}
