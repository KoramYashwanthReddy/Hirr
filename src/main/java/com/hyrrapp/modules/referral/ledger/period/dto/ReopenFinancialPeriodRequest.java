package com.hyrrapp.modules.referral.ledger.period.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReopenFinancialPeriodRequest {

    @NotBlank(message = "Reopen reason is required")
    private String reopenReason;

    private String authorizationReference;
}

