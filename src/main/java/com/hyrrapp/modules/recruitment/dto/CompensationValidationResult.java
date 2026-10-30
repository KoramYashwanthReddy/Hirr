package com.hyrrapp.modules.recruitment.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CompensationValidationResult {

    private Boolean isValid;
    private Boolean isOutOfRange;
    private BigDecimal proposedBaseSalary;
    private BigDecimal jobSalaryMin;
    private BigDecimal jobSalaryMax;
    private String currency;
    private String payPeriod;
    private BigDecimal totalTargetCash;
    private Boolean requiresCompensationException;
    private List<String> warnings;
    private List<String> violations;
}

