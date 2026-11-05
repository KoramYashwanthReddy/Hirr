package com.hyrrapp.search.readiness;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Result record for an individual production readiness gate evaluation.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProductionReadinessGateResult {
    private String gateCode;
    private String requirement;
    private ProductionReadinessStatus status;
    private String responsibleComponent;
    private String evidenceSummary;
    private String knownGaps;
    private String requiredAction;
}

