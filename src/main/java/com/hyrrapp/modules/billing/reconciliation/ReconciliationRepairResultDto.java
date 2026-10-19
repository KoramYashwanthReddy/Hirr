package com.hyrrapp.modules.billing.reconciliation;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReconciliationRepairResultDto {
    private String discrepancyRef;
    private boolean repaired;
    private DiscrepancyStatus status;
    private String actionTaken;
    private String errorMessage;

    public boolean isSuccess() {
        return repaired;
    }
}
