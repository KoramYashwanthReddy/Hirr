package com.hyrrapp.modules.referral.superadmin.financial.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ExecuteFinancialReconciliationRequest {

    private String scope; // ALL, WALLET_LEDGER, REWARD_LEDGER, BUDGET_ALLOCATION
    private Long companyId;
    private String triggerReason;
}

