package com.hyrrapp.common.operations.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ExecuteDrillRequest {
    private String runbookId;
    private String drillType; // DOCUMENTATION_REVIEW, STATIC_PROCEDURE_REVIEW, AUTOMATED_TEST, CONTROLLED_SIMULATION, NON_PROD_DRILL
    private String environment; // STAGING, TEST, DR_SANDBOX
    private Integer durationMinutes;
    private String findings;
    private String drillName; // alias
    private String plannedScenario; // alias
    private String outcome; // SUCCESS, PARTIAL_SUCCESS, FAILED

    public String resolveFindings() {
        if (findings != null && !findings.isBlank()) return findings;
        if (plannedScenario != null && !plannedScenario.isBlank()) return plannedScenario;
        return "Simulated drill completed successfully without production impact.";
    }

    public String resolveDrillType() {
        if (drillType != null && !drillType.isBlank()) return drillType.toUpperCase();
        return "CONTROLLED_SIMULATION";
    }

    public String resolveEnvironment() {
        if (environment != null && !environment.isBlank()) return environment.toUpperCase();
        return "STAGING";
    }
}
