package com.hyrrapp.modules.support.contracts.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ContractGovernanceSummaryDto {
    private String versioningStrategy;
    private String canonicalPrefix;
    private String errorSchemaStandard;
    private int totalContracts;
    private int verifiedContracts;
    private int plannedContracts;
    private int internalMeshContracts;
    private int externalContracts;
    private Map<String, Integer> contractsByClassification;
    private List<String> compatibilityRules;
}

