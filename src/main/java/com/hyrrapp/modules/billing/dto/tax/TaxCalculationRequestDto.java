package com.hyrrapp.modules.billing.dto.tax;

import jakarta.validation.constraints.DecimalMin;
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
public class TaxCalculationRequestDto {

    private Long billingAccountId;

    private String countryCode;

    private String stateRegionCode;

    private String postalCode;

    @Builder.Default
    private String categoryCode = "STANDARD_SERVICES";

    @Builder.Default
    private String currency = "INR";

    @NotNull(message = "grossAmount is required")
    @DecimalMin(value = "0.00", message = "grossAmount must be non-negative")
    private BigDecimal grossAmount;

    @Builder.Default
    private BigDecimal discountAmount = BigDecimal.ZERO;

    @Builder.Default
    private String contextType = "CHECKOUT_QUOTE";

    private String contextReferenceId;

    private LocalDateTime transactionDate;
}
