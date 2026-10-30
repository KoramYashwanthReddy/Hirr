package com.hyrrapp.modules.recruitment.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CandidateCounterproposalRequest {

    @NotNull(message = "Proposed base salary is required")
    @DecimalMin(value = "0.01", message = "Base salary must be greater than zero")
    private BigDecimal proposedBaseSalary;

    private String currency;

    private String payPeriod;

    private BigDecimal proposedVariableCompensation;

    private BigDecimal proposedSignOnBonus;

    private LocalDateTime proposedStartDate;

    private String comments;
}

