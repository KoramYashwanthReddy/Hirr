package com.hyrrapp.modules.billing.contract.dto;

import com.hyrrapp.modules.billing.contract.domain.ContractDiscountType;
import com.hyrrapp.modules.billing.entity.BillingInterval;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CreateContractVersionRequest {

    private Long planId;
    private Long planVersionId;
    private String customPlanName;
    private String currency;
    private BillingInterval billingInterval;

    @NotNull(message = "Negotiated price is required")
    @DecimalMin(value = "0.0", message = "Negotiated price cannot be negative")
    private BigDecimal negotiatedPrice;

    @Min(value = 1, message = "Committed seats must be at least 1")
    private Integer committedSeats;

    @DecimalMin(value = "0.0", message = "Additional seat price cannot be negative")
    private BigDecimal additionalSeatPrice;

    private ContractDiscountType discountType;
    private BigDecimal discountValue;

    @NotNull(message = "Effective start date is required")
    private LocalDateTime effectiveStartDate;

    @NotNull(message = "Effective end date is required")
    private LocalDateTime effectiveEndDate;

    @NotBlank(message = "Change reason is required")
    private String changeReason;
}
