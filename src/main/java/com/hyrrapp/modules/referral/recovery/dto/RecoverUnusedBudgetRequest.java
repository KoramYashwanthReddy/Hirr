package com.hyrrapp.modules.referral.recovery.dto;

import jakarta.validation.constraints.DecimalMin;
import lombok.*;

import java.math.BigDecimal;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RecoverUnusedBudgetRequest {

    @DecimalMin(value = "0.01", message = "Recovery amount must be strictly greater than 0")
    private BigDecimal amount;

    private String notes;

    private String idempotencyKey;

    private String reasonCode;
}

