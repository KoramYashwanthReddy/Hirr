package com.hyrrapp.modules.referral.ledger.period.dto;

import com.hyrrapp.modules.referral.ledger.period.enums.FinancialPeriodType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateFinancialPeriodRequest {

    private Long companyId;

    @NotBlank(message = "Period name is required")
    private String periodName;

    @NotNull(message = "Period type is required")
    @Builder.Default
    private FinancialPeriodType periodType = FinancialPeriodType.MONTHLY;

    @NotNull(message = "Period start is required")
    private LocalDateTime periodStart;

    @NotNull(message = "Period end is required")
    private LocalDateTime periodEnd;

    @Builder.Default
    private String currency = "USD";

    private String closingNotes;

    private String idempotencyKey;
}

