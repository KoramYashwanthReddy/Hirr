package com.hyrrapp.modules.referral.budget.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ConfigureFinancialLimitsRequest {

    @NotBlank(message = "Currency code is required")
    @Size(min = 3, max = 3, message = "Currency must be a 3-letter ISO code")
    private String currency;

    @DecimalMin(value = "0.0", inclusive = true, message = "Monthly spend limit cannot be negative")
    private BigDecimal maxMonthlySpend;

    @DecimalMin(value = "0.0", inclusive = true, message = "Individual reservation limit cannot be negative")
    private BigDecimal maxIndividualReservation;

    @DecimalMin(value = "0.0", inclusive = true, message = "Outstanding reservations limit cannot be negative")
    private BigDecimal maxOutstandingReservationsAmount;
}

