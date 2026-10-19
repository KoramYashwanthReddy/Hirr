package com.hyrrapp.modules.billing.dto.ledger;

import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FinancialAdjustmentApprovalDto {

    @NotNull(message = "approved flag is required")
    private Boolean approved;

    private String approvalNotes;
}
