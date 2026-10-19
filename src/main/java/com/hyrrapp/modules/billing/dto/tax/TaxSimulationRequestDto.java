package com.hyrrapp.modules.billing.dto.tax;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TaxSimulationRequestDto {

    @NotBlank(message = "Country code is required")
    private String countryCode;

    private String stateRegionCode;

    private String postalCode;

    @Builder.Default
    private String categoryCode = "STANDARD_SERVICES";

    @Builder.Default
    private String currency = "INR";

    @NotNull(message = "Gross amount is required")
    @DecimalMin(value = "0.00", message = "Gross amount must be non-negative")
    private BigDecimal grossAmount;

    @Builder.Default
    private BigDecimal discountAmount = BigDecimal.ZERO;

    private String customerClassification; // INDIVIDUAL_B2C, BUSINESS_B2B

    private String taxId;

    private Boolean forceExempt;

    private LocalDateTime simulationDate;
}
