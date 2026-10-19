package com.hyrrapp.modules.billing.reconciliation;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReconciliationRunRequestDto {
    private ReconciliationRunType runType;
    private ReconciliationScope scope;
    private Long scopeTargetId;
    private boolean dryRun;
    private String triggeredBy;
}
