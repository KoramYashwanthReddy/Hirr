package com.hyrrapp.modules.support.contracts.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ContractCompatibilityCheckDto {
    private String contractId;
    private String targetVersion;
    private boolean backwardCompatible;
    private List<String> breakingChanges;
    private List<String> nonBreakingChanges;
    private String migrationAdvice;
}

