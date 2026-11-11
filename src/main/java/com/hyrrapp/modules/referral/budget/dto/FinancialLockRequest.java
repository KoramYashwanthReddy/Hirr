package com.hyrrapp.modules.referral.budget.dto;

import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FinancialLockRequest {

    @NotNull(message = "Lock status is required")
    private Boolean locked;

    private String reason;
}

