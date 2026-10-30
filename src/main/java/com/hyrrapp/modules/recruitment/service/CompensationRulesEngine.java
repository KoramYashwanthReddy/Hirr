package com.hyrrapp.modules.recruitment.service;

import com.hyrrapp.modules.recruitment.dto.CompensationValidationResult;

import java.math.BigDecimal;

public interface CompensationRulesEngine {

    CompensationValidationResult validateCompensation(
            Long jobId,
            BigDecimal baseSalary,
            String currency,
            String payPeriod,
            BigDecimal variableCompensation,
            BigDecimal signOnBonus
    );
}

