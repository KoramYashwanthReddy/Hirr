package com.hyrrapp.modules.referral.budget.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.math.BigDecimal;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AllocateCampaignBudgetRequest {

    @NotNull(message = "Allocation amount is required")
    @DecimalMin(value = "1.00", message = "Minimum allocation amount is 1.00")
    @JsonProperty("amount")
    private BigDecimal amount;

    @JsonProperty("currency")
    private String currency;

    @JsonProperty("idempotencyKey")
    private String idempotencyKey;

    @JsonProperty("notes")
    private String notes;
}

