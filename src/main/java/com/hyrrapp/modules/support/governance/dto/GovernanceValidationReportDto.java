package com.hyrrapp.modules.support.governance.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class GovernanceValidationReportDto {
    private boolean valid;
    private int totalAdrsChecked;
    private int totalNfrsChecked;
    private int totalAcceptanceCriteriaChecked;
    private List<String> errors;
    private List<String> warnings;
    private String validationSummary;
}

