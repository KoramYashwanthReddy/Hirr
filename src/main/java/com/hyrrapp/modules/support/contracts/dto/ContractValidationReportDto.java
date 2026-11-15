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
public class ContractValidationReportDto {
    private boolean valid;
    private int totalContractsChecked;
    private int passedChecks;
    private int errorCount;
    private int warningCount;
    private List<String> errorMessages;
    private List<String> warningMessages;
    private List<String> verifiedInvariants;
}

