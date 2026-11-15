package com.hyrrapp.modules.support.matrix.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MatrixValidationReportDto {
    private boolean valid;
    private int totalServicesChecked;
    private int totalDependenciesChecked;
    private int totalContractsChecked;
    private List<String> errors;
    private List<String> warnings;
    private String validationSummary;
}

