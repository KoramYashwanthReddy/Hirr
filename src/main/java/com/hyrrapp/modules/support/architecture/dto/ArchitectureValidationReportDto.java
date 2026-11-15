package com.hyrrapp.modules.support.architecture.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ArchitectureValidationReportDto {
    private boolean valid;
    private int totalContextsChecked;
    private int totalServicesChecked;
    private int totalEventsChecked;
    private int totalOwnershipRecordsChecked;
    private List<String> errors;
    private List<String> warnings;
    private String validationSummary;
}

