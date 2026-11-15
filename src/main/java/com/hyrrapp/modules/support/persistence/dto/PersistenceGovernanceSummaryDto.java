package com.hyrrapp.modules.support.persistence.dto;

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
public class PersistenceGovernanceSummaryDto {
    private String selectedModel;
    private String rationale;
    private int totalDomains;
    private int implementedDomains;
    private int plannedDomains;
    private int totalOwnedTables;
    private Map<String, Integer> domainsByIsolationModel;
    private Map<String, Integer> domainsBySensitivity;
    private List<String> governanceRules;
}

