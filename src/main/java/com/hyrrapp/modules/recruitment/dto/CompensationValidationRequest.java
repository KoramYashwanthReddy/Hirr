package com.hyrrapp.modules.recruitment.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CompensationValidationRequest {

    @NotNull(message = "Job ID is required")
    private Long jobId;

    @NotNull(message = "Base salary is required")
    @Positive(message = "Base salary must be positive")
    private BigDecimal baseSalary;

    @Builder.Default
    private String currency = "USD";

    @Builder.Default
    private String payPeriod = "ANNUAL";

    private BigDecimal variableCompensation;

    private BigDecimal signOnBonus;
}

