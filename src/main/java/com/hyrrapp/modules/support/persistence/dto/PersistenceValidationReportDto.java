package com.hyrrapp.modules.support.persistence.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PersistenceValidationReportDto {
    private boolean valid;
    private int totalDomainsChecked;
    private int passedChecks;
    private int errorCount;
    private int warningCount;
    private List<String> errorMessages;
    private List<String> warningMessages;
    private List<String> verifiedInvariants;
}

