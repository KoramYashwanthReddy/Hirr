package com.hyrrapp.modules.referral.credits.dto;

import com.hyrrapp.modules.referral.credits.model.FeatureRedemptionContractSpec;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class HirrCreditsDomainOverviewDto {
    private String moduleName;
    private Integer moduleNumber;
    private LocalDateTime generatedAt;
    private boolean monetaryEquivalenceForbidden;
    private boolean cashWithdrawalsForbidden;
    private boolean crossAccountTransfersForbiddenByDefault;
    private boolean companyMonetaryAccountingPreserved;
    private Map<String, String> conceptDefinitions;
    private List<String> supportedAccountTypes;
    private List<String> supportedTransactionTypes;
    private List<String> supportedLifecycleStates;
    private List<FeatureRedemptionContractSpec> featureRedemptionContracts;
    private List<String> unresolvedBusinessDecisions;
}

