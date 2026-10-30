package com.hyrrapp.modules.recruitment.compensation.dto;

import com.hyrrapp.modules.recruitment.compensation.enums.CompensationComponentCategory;
import com.hyrrapp.modules.recruitment.compensation.enums.DataProvenanceType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CompensationComponentDto {

    private CompensationComponentCategory category;
    private String name;
    private BigDecimal amount;
    private BigDecimal amountMax;
    private String formattedAmount;
    private String currency;
    private String payPeriod;
    private boolean isRecurring;
    private boolean isGuaranteed;
    private boolean isCash;
    private String conditions;
    private DataProvenanceType provenance;
}

