package com.hyrrapp.modules.referral.budget.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.hyrrapp.modules.referral.budget.enums.BudgetAllocationType;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.math.BigDecimal;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ModifyCampaignBudgetRequest {

    @NotNull(message = "Allocation action type (INCREASE or DECREASE) is required")
    @JsonProperty("action")
    private BudgetAllocationType action;

    @NotNull(message = "Modification amount is required")
    @DecimalMin(value = "1.00", message = "Modification amount must be at least 1.00")
    @JsonProperty("amount")
    private BigDecimal amount;

    @JsonProperty("notes")
    private String notes;
}

